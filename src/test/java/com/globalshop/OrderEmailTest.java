package com.globalshop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doThrow;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.testcontainers.containers.GenericContainer;

import com.globalshop.cart.Cart;
import com.globalshop.common.Money;
import com.globalshop.notify.OrderEmailJob;
import com.globalshop.notify.OrderEmails;
import com.globalshop.order.CheckoutForm;
import com.globalshop.order.OrderService;
import com.globalshop.order.ShopOrder;
import com.globalshop.payment.Payment;
import com.globalshop.payment.PaymentService;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Customer emails over real SMTP into Mailpit. The scheduled job is pushed out of the way; tests run it
 * themselves. Uses variant POUR-WHT, which only this class changes.
 */
class OrderEmailTest extends PostgresIntegrationTest {

    private static final String SKU = "POUR-WHT";

    @SuppressWarnings("resource")
    static final GenericContainer<?> MAILPIT = new GenericContainer<>("axllent/mailpit:latest").withExposedPorts(1025, 8025);

    static {
        MAILPIT.start();
    }

    @DynamicPropertySource
    static void mail(DynamicPropertyRegistry registry) {
        registry.add("spring.mail.host", MAILPIT::getHost);
        registry.add("spring.mail.port", () -> MAILPIT.getMappedPort(1025));
        registry.add("spring.mail.properties.mail.smtp.auth", () -> "false");
        registry.add("spring.mail.properties.mail.smtp.starttls.enable", () -> "false");
        registry.add("shop.mail.from", () -> "orders@shop.test");
        registry.add("shop.mail.reply-to", () -> "help@shop.test");
        registry.add("shop.mail.poll-interval", () -> "PT1H");
        registry.add("shop.mail.poll-initial-delay", () -> "PT1H");
    }

    @Autowired OrderService orderService;
    @Autowired PaymentService paymentService;
    @Autowired OrderEmails orderEmails;
    @Autowired OrderEmailJob job;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    @MockitoSpyBean JavaMailSender mailSender;

    private final HttpClient http = HttpClient.newHttpClient();
    private long variantId;

    @BeforeEach
    void setUp() {
        jdbc.update("update product_variants set stock = 1000 where sku = ?", SKU);
        variantId = jdbc.queryForObject("select id from product_variants where sku = ?", Long.class, SKU);
    }

    @Test
    void paidOrderGetsExactlyOneConfirmation() throws Exception {
        ShopOrder o = placeOrder();
        Payment p = startCheckout(o);
        paymentService.handlePaymentSucceeded(p.getProviderSessionId(), "pi_mail_1", minor(p), p.getCurrency());
        paymentService.handlePaymentSucceeded(p.getProviderSessionId(), "pi_mail_1", minor(p), p.getCurrency());
        job.run();
        job.run();

        List<JsonNode> inbox = inbox(o.getEmail());
        assertThat(inbox).hasSize(1);
        JsonNode mail = message(inbox.getFirst());
        assertThat(mail.path("Subject").asString()).isEqualTo("Order " + o.getOrderNo() + " confirmed · Global Shop");
        assertThat(mail.path("From").path("Address").asString()).isEqualTo("orders@shop.test");
        assertThat(mail.path("ReplyTo").get(0).path("Address").asString()).isEqualTo("help@shop.test");
        String orderLink = "/orders/" + o.getOrderNo() + "?token=" + o.getAccessToken();
        assertThat(mail.path("HTML").asString()).contains("$76.00").contains(orderLink)
                .contains("Thanks, your order is confirmed");
        assertThat(mail.path("Text").asString()).contains("Total     $76.00").contains(orderLink);
        assertThat(status(o)).containsExactly("ORDER_CONFIRMED:SENT");
    }

    @Test
    void shippingEmailsOnceWithTheTrackingNumberCurrentWhenSent() throws Exception {
        ShopOrder o = paidOrder();
        orderService.ship(o.getId(), "DHL", "TRK-WRONG");
        orderService.ship(o.getId(), "DHL", "TRK-FIXED");   // admin corrects a typo
        job.run();

        List<JsonNode> inbox = inbox(o.getEmail());
        assertThat(inbox).hasSize(2);
        JsonNode shipped = inbox.stream().map(this::message)
                .filter(m -> m.path("Subject").asString().contains("has shipped")).findFirst().orElseThrow();
        assertThat(shipped.path("Text").asString()).contains("Carrier: DHL").contains("Tracking number: TRK-FIXED")
                .doesNotContain("TRK-WRONG");
        assertThat(status(o)).containsExactly("ORDER_CONFIRMED:SENT", "ORDER_SHIPPED:SENT");
    }

    @Test
    void paymentHeldForReviewEmailsOnlyOnceAnAdminConfirmsIt() throws Exception {
        ShopOrder o = placeOrder();
        Payment p = startCheckout(o);
        paymentService.handlePaymentSucceeded(p.getProviderSessionId(), "pi_mail_review", minor(p) - 100, p.getCurrency());
        job.run();
        assertThat(inbox(o.getEmail())).isEmpty();

        orderService.confirmPayment(o.getId());
        job.run();
        assertThat(inbox(o.getEmail())).hasSize(1);
    }

    @Test
    void smtpFailureIsRetriedLaterAndThenDelivered() throws Exception {
        doThrow(new MailSendException("connection refused")).doCallRealMethod()
                .when(mailSender).send(any(jakarta.mail.internet.MimeMessage.class));
        ShopOrder o = paidOrder();
        job.run();

        assertThat(inbox(o.getEmail())).isEmpty();
        var row = jdbc.queryForMap("select status, attempts, last_error, next_attempt_at from order_emails where order_id = ?", o.getId());
        assertThat(row.get("status")).isEqualTo("PENDING");
        assertThat(row.get("attempts")).isEqualTo(1);
        assertThat((String) row.get("last_error")).contains("connection refused");
        assertThat(((java.sql.Timestamp) row.get("next_attempt_at")).toInstant()).isAfter(Instant.now().plusSeconds(50));

        job.run();   // not due yet
        assertThat(inbox(o.getEmail())).isEmpty();

        jdbc.update("update order_emails set next_attempt_at = now() where order_id = ?", o.getId());
        job.run();
        assertThat(inbox(o.getEmail())).hasSize(1);
        assertThat(status(o)).containsExactly("ORDER_CONFIRMED:SENT");
    }

    @Test
    void adminCanResendAnEmail() throws Exception {
        ShopOrder o = paidOrder();
        job.run();
        Long emailId = jdbc.queryForObject("select id from order_emails where order_id = ?", Long.class, o.getId());

        orderEmails.resend(o.getId(), emailId);
        job.run();
        assertThat(inbox(o.getEmail())).hasSize(2);
    }

    @Test
    void severalNodesRunningTheJobSendEachEmailOnce() throws Exception {
        List<ShopOrder> placed = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            placed.add(paidOrder());
        }
        Concurrently.run(4, () -> {
            job.run();
            return null;
        });
        for (ShopOrder o : placed) {
            assertThat(inbox(o.getEmail())).as(o.getEmail()).hasSize(1);
        }
    }

    // ---- helpers ----

    private ShopOrder placeOrder() {
        Cart cart = new Cart();
        cart.add(variantId, 1);   // 68.00 + 8.00 shipping
        CheckoutForm f = new CheckoutForm();
        f.setEmail("mail-" + System.nanoTime() + "@example.com");
        f.setFullName("Mia Mailtest");
        f.setLine1("1 Main St");
        f.setCity("Austin");
        f.setState("TX");
        f.setPostalCode("78701");
        f.setCountry("US");
        return orderService.placeOrder(cart, f, null);
    }

    private ShopOrder paidOrder() {
        ShopOrder o = placeOrder();
        Payment p = startCheckout(o);
        paymentService.handlePaymentSucceeded(p.getProviderSessionId(), "pi_" + o.getOrderNo(), minor(p), p.getCurrency());
        return o;
    }

    private Payment startCheckout(ShopOrder o) {
        paymentService.startCheckout(o.getOrderNo(), o.getAccessToken());
        return paymentService.paymentsOf(o.getId()).getFirst();
    }

    private static long minor(Payment p) {
        return Money.toMinorUnits(p.getAmount(), p.getCurrency());
    }

    private List<String> status(ShopOrder o) {
        return jdbc.queryForList("select kind || ':' || status from order_emails where order_id = ? order by id",
                String.class, o.getId());
    }

    private List<JsonNode> inbox(String recipient) throws Exception {
        String query = URLEncoder.encode("to:\"" + recipient + "\"", StandardCharsets.UTF_8);
        List<JsonNode> result = new ArrayList<>();
        mailpit("/api/v1/search?query=" + query).path("messages").forEach(result::add);
        return result;
    }

    private JsonNode message(JsonNode summary) {
        try {
            return mailpit("/api/v1/message/" + summary.path("ID").asString());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private JsonNode mailpit(String path) throws Exception {
        URI uri = URI.create("http://" + MAILPIT.getHost() + ":" + MAILPIT.getMappedPort(8025) + path);
        HttpResponse<String> response = http.send(HttpRequest.newBuilder(uri).GET().build(), HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).as(path).isEqualTo(200);
        return json.readTree(response.body());
    }
}
