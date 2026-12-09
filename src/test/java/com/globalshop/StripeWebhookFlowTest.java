package com.globalshop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.globalshop.cart.Cart;
import com.globalshop.common.Money;
import com.globalshop.order.CheckoutForm;
import com.globalshop.order.OrderRepository;
import com.globalshop.order.OrderService;
import com.globalshop.order.OrderStatus;
import com.globalshop.order.ShopOrder;
import com.globalshop.payment.Payment;
import com.globalshop.payment.PaymentService;
import com.globalshop.payment.PaymentStatus;
import com.sun.net.httpserver.HttpServer;

/**
 * The Stripe integration end to end with PAYMENT_PROVIDER=stripe: the real {@code StripePaymentGateway} talks to a
 * local fake of the Stripe API, and Stripe's webhooks are posted, signed, to the real endpoint.
 * Uses variant TOTE-NAT, which only this class changes.
 */
class StripeWebhookFlowTest extends PostgresIntegrationTest {

    private static final String SECRET = "whsec_integration_test";
    private static final String SKU = "TOTE-NAT";
    private static final FakeStripe STRIPE = FakeStripe.start();

    @DynamicPropertySource
    static void stripe(DynamicPropertyRegistry registry) {
        registry.add("shop.payment.provider", () -> "stripe");
        registry.add("shop.payment.stripe.secret-key", () -> "sk_test_integration");
        registry.add("shop.payment.stripe.webhook-secret", () -> SECRET);
        registry.add("shop.payment.stripe.api-base", STRIPE::baseUrl);
    }

    @AfterAll
    static void stopStripe() {
        STRIPE.server.stop(0);
    }

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired OrderRepository orders;
    @Autowired PaymentService paymentService;
    @MockitoSpyBean OrderService orderService;

    private long variantId;
    private int stockBefore;

    @BeforeEach
    void setUp() {
        jdbc.update("update product_variants set stock = 100 where sku = ?", SKU);
        variantId = jdbc.queryForObject("select id from product_variants where sku = ?", Long.class, SKU);
        stockBefore = stock();
        STRIPE.requests.clear();
    }

    @AfterEach
    void tearDown() {
        jdbc.update("update product_variants set stock = 100 where sku = ?", SKU);
    }

    @Test
    void checkoutAndSignedWebhookMarkPaidOnceEvenWhenRedelivered() throws Exception {
        ShopOrder o = placeOrder(2);
        String url = paymentService.startCheckout(o.getOrderNo(), o.getAccessToken());

        assertThat(url).startsWith("https://checkout.stripe.com/");
        FakeStripe.Request create = STRIPE.only("/v1/checkout/sessions");
        assertThat(create.idempotencyKey()).isNotBlank();
        assertThat(create.body()).contains("client_reference_id=" + o.getOrderNo())
                .contains("line_items%5B0%5D%5Bquantity%5D=2")
                .contains("line_items%5B0%5D%5Bprice_data%5D%5Bunit_amount%5D=4500");

        Payment p = payment(o);
        String event = completed(newId("evt"), p, "pi_paid_once", "paid");
        webhook(event).andExpect(status().isOk());
        webhook(event).andExpect(status().isOk());   // Stripe redelivers: acknowledged, not applied twice

        ShopOrder after = reload(o);
        assertThat(after.getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(after.getAdminNote()).isNull();
        assertThat(payment(o).getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);
        assertThat(payment(o).getProviderPaymentId()).isEqualTo("pi_paid_once");
        assertThat(stock()).isEqualTo(stockBefore - 2);
        assertThat(eventsRecorded(idOf(event))).isEqualTo(1);
    }

    @Test
    void unsignedOrBadlySignedWebhooksAreRejectedAndChangeNothing() throws Exception {
        ShopOrder o = placeOrder(1);
        paymentService.startCheckout(o.getOrderNo(), o.getAccessToken());
        Payment p = payment(o);
        String event = completed(newId("evt"), p, "pi_forged", "paid");
        long now = Instant.now().getEpochSecond();

        webhook(event, null).andExpect(status().isBadRequest());
        webhook(event, "t=" + now + ",v1=" + sign(now, event, "whsec_wrong")).andExpect(status().isBadRequest());
        webhook(event, "t=" + now + ",v1=" + sign(now, event.replace("\"paid\"", "\"paid\" "), SECRET))
                .andExpect(status().isBadRequest());
        long stale = now - 600;   // outside the 5-minute replay window
        webhook(event, "t=" + stale + ",v1=" + sign(stale, event, SECRET)).andExpect(status().isBadRequest());

        assertThat(reload(o).getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        assertThat(eventsRecorded(idOf(event))).isZero();
        // The rejected deliveries didn't burn the event id: the genuine one still applies.
        webhook(event).andExpect(status().isOk());
        assertThat(reload(o).getStatus()).isEqualTo(OrderStatus.PAID);
    }

    @Test
    void failedHandlingRollsBackTheEventSoStripesRetryIsApplied() throws Exception {
        ShopOrder o = placeOrder(1);
        paymentService.startCheckout(o.getOrderNo(), o.getAccessToken());
        String event = completed(newId("evt"), payment(o), "pi_retry", "paid");

        doThrow(new IllegalStateException("database hiccup")).doCallRealMethod()
                .when(orderService).onPaymentSucceeded(any(), any());
        assertThatThrownBy(() -> webhook(event)).hasRootCauseMessage("database hiccup");   // → 500, Stripe retries

        assertThat(eventsRecorded(idOf(event))).isZero();
        assertThat(payment(o).getStatus()).isEqualTo(PaymentStatus.CREATED);
        assertThat(reload(o).getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);

        webhook(event).andExpect(status().isOk());
        assertThat(reload(o).getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(eventsRecorded(idOf(event))).isEqualTo(1);
    }

    @Test
    void delayedPaymentMethodIsPaidOnlyWhenTheAsyncSuccessArrives() throws Exception {
        ShopOrder o = placeOrder(1);
        paymentService.startCheckout(o.getOrderNo(), o.getAccessToken());
        Payment p = payment(o);

        webhook(completed(newId("evt"), p, "pi_bank", "unpaid")).andExpect(status().isOk());
        assertThat(reload(o).getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);

        webhook(event(newId("evt"), "checkout.session.async_payment_succeeded",
                checkoutSession(p, "pi_bank", "paid"))).andExpect(status().isOk());
        assertThat(reload(o).getStatus()).isEqualTo(OrderStatus.PAID);
    }

    @Test
    void refundsFromTheStripeDashboardArriveByWebhook() throws Exception {
        ShopOrder o = placeOrder(2);
        paymentService.startCheckout(o.getOrderNo(), o.getAccessToken());
        Payment p = payment(o);
        long total = Money.toMinorUnits(p.getAmount(), p.getCurrency());
        webhook(completed(newId("evt"), p, "pi_refunds", "paid")).andExpect(status().isOk());

        webhook(chargeRefunded("pi_refunds", 1500, false)).andExpect(status().isOk());
        assertThat(reload(o).getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(refunded(p)).isEqualByComparingTo("15.00");
        assertThat(stock()).isEqualTo(stockBefore - 2);

        webhook(chargeRefunded("pi_refunds", total, true)).andExpect(status().isOk());
        assertThat(reload(o).getStatus()).isEqualTo(OrderStatus.REFUNDED);
        assertThat(payment(o).getStatus()).isEqualTo(PaymentStatus.REFUNDED);
        assertThat(refunded(p)).isEqualByComparingTo(p.getAmount());
        assertThat(stock()).isEqualTo(stockBefore);
    }

    @Test
    void adminRefundCallsStripeWithAStableIdempotencyKey() throws Exception {
        ShopOrder o = placeOrder(1);
        paymentService.startCheckout(o.getOrderNo(), o.getAccessToken());
        Payment p = payment(o);
        webhook(completed(newId("evt"), p, "pi_admin_refund", "paid")).andExpect(status().isOk());

        paymentService.refundByAdmin(o.getId());

        FakeStripe.Request refund = STRIPE.only("/v1/refunds");
        assertThat(refund.body()).contains("payment_intent=pi_admin_refund");
        assertThat(refund.idempotencyKey()).isEqualTo("refund-" + p.getId());
        assertThat(reload(o).getStatus()).isEqualTo(OrderStatus.REFUNDED);
        assertThat(stock()).isEqualTo(stockBefore);
    }

    @Test
    void cancellingAnOrderExpiresItsOpenStripeCheckout() throws Exception {
        ShopOrder o = placeOrder(1);
        paymentService.startCheckout(o.getOrderNo(), o.getAccessToken());
        Payment p = payment(o);

        orderService.cancelByCustomer(o.getOrderNo(), o.getAccessToken());

        STRIPE.only("/v1/checkout/sessions/" + p.getProviderSessionId() + "/expire");
        assertThat(reload(o).getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(stock()).isEqualTo(stockBefore);
    }

    // ---- Stripe events ----

    private static String completed(String id, Payment p, String paymentIntent, String paymentStatus) {
        return event(id, "checkout.session.completed", checkoutSession(p, paymentIntent, paymentStatus));
    }

    private static String checkoutSession(Payment p, String paymentIntent, String paymentStatus) {
        return """
                {"id":"%s","object":"checkout.session","payment_intent":"%s","amount_total":%d,"currency":"%s","payment_status":"%s"}"""
                .formatted(p.getProviderSessionId(), paymentIntent, Money.toMinorUnits(p.getAmount(), p.getCurrency()),
                        p.getCurrency().toLowerCase(), paymentStatus);
    }

    private static String chargeRefunded(String paymentIntent, long amountRefunded, boolean full) {
        return event(newId("evt"), "charge.refunded", """
                {"id":"%s","object":"charge","payment_intent":"%s","amount_refunded":%d,"currency":"usd","refunded":%s}"""
                .formatted(newId("ch"), paymentIntent, amountRefunded, full));
    }

    private static String event(String id, String type, String object) {
        return """
                {"id":"%s","object":"event","type":"%s","data":{"object":%s}}""".formatted(id, type, object);
    }

    private static String idOf(String event) {
        return event.substring(event.indexOf("\"id\":\"") + 6, event.indexOf("\",\"object\""));
    }

    private static final AtomicInteger IDS = new AtomicInteger();

    private static String newId(String prefix) {
        return prefix + "_test_" + System.nanoTime() + "_" + IDS.incrementAndGet();
    }

    private ResultActions webhook(String payload) throws Exception {
        long t = Instant.now().getEpochSecond();
        return webhook(payload, "t=" + t + ",v1=" + sign(t, payload, SECRET));
    }

    private ResultActions webhook(String payload, String signature) throws Exception {
        var request = post("/payment/webhook/stripe").contentType(MediaType.APPLICATION_JSON).content(payload);
        if (signature != null) {
            request.header("Stripe-Signature", signature);
        }
        return mvc.perform(request);
    }

    /** Signs like Stripe does: HMAC-SHA256 of "{t}.{payload}", hex encoded (independent of the app's verifier). */
    private static String sign(long t, String payload, String secret) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal((t + "." + payload).getBytes(StandardCharsets.UTF_8)));
    }

    // ---- helpers ----

    private ShopOrder placeOrder(int qty) {
        Cart cart = new Cart();
        cart.add(variantId, qty);
        CheckoutForm f = new CheckoutForm();
        f.setEmail("stripe-it@example.com");
        f.setFullName("Stripe Test");
        f.setLine1("1 Main St");
        f.setCity("Austin");
        f.setPostalCode("78701");
        f.setCountry("US");
        return orderService.placeOrder(cart, f, null);
    }

    private Payment payment(ShopOrder o) {
        return paymentService.paymentsOf(o.getId()).getFirst();
    }

    private ShopOrder reload(ShopOrder o) {
        return orders.findById(o.getId()).orElseThrow();
    }

    private int stock() {
        return jdbc.queryForObject("select stock from product_variants where sku = ?", Integer.class, SKU);
    }

    private java.math.BigDecimal refunded(Payment p) {
        return jdbc.queryForObject("select refunded_amount from payments where id = ?", java.math.BigDecimal.class, p.getId());
    }

    private int eventsRecorded(String eventId) {
        return jdbc.queryForObject("select count(*) from payment_events where provider = 'stripe' and event_id = ?",
                Integer.class, eventId);
    }

    /** Just enough of the Stripe API for the gateway: create / expire checkout sessions and create refunds. */
    static final class FakeStripe {

        record Request(String path, String body, String idempotencyKey) {
        }

        final HttpServer server;
        final ConcurrentLinkedQueue<Request> requests = new ConcurrentLinkedQueue<>();
        private final AtomicInteger sessions = new AtomicInteger();

        private FakeStripe(HttpServer server) {
            this.server = server;
        }

        static FakeStripe start() {
            try {
                HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
                FakeStripe fake = new FakeStripe(server);
                server.createContext("/", exchange -> {
                    String path = exchange.getRequestURI().getPath();
                    String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                    fake.requests.add(new Request(path, body, exchange.getRequestHeaders().getFirst("Idempotency-Key")));
                    String response;
                    if (path.equals("/v1/checkout/sessions")) {
                        String id = "cs_test_" + System.nanoTime() + "_" + fake.sessions.incrementAndGet();
                        response = """
                                {"id":"%s","url":"https://checkout.stripe.com/c/pay/%s","expires_at":%d}"""
                                .formatted(id, id, Instant.now().plusSeconds(31 * 60).getEpochSecond());
                    } else if (path.startsWith("/v1/checkout/sessions/") && path.endsWith("/expire")) {
                        response = "{\"status\":\"expired\"}";
                    } else if (path.equals("/v1/refunds")) {
                        response = "{\"id\":\"re_test\",\"status\":\"succeeded\"}";
                    } else {
                        exchange.sendResponseHeaders(404, -1);
                        exchange.close();
                        return;
                    }
                    byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
                    exchange.getResponseHeaders().set("Content-Type", "application/json");
                    exchange.sendResponseHeaders(200, bytes.length);
                    exchange.getResponseBody().write(bytes);
                    exchange.close();
                });
                server.start();
                return fake;
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }

        String baseUrl() {
            return "http://127.0.0.1:" + server.getAddress().getPort();
        }

        /** The single request made to {@code path} since the test started. */
        Request only(String path) {
            List<Request> matching = requests.stream().filter(r -> r.path().equals(path)).toList();
            assertThat(matching).as("requests to " + path).hasSize(1);
            return matching.getFirst();
        }
    }
}
