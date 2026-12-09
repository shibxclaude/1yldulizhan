package com.globalshop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import com.globalshop.cart.Cart;

import jakarta.servlet.http.Cookie;
import com.globalshop.common.BusinessException;
import com.globalshop.common.Money;
import com.globalshop.order.CheckoutForm;
import com.globalshop.order.OrderRepository;
import com.globalshop.order.OrderService;
import com.globalshop.order.OrderStatus;
import com.globalshop.order.ShopOrder;
import com.globalshop.payment.Payment;
import com.globalshop.payment.PaymentService;

/**
 * Order / payment state machine against a real PostgreSQL. Uses the demo catalog from V2:
 * variant TEE-WHT-M is changed only by this class.
 */
class OrderPaymentFlowTest extends PostgresIntegrationTest {

    private static final String SKU = "TEE-WHT-M";

    @Autowired OrderService orderService;
    @Autowired PaymentService paymentService;
    @Autowired OrderRepository orders;
    @Autowired JdbcTemplate jdbc;
    @Autowired MockMvc mvc;

    private long variantId;
    private int stockBefore;

    @BeforeEach
    void setUp() {
        jdbc.update("update product_variants set stock = 50 where sku = ?", SKU);
        variantId = jdbc.queryForObject("select id from product_variants where sku = ?", Long.class, SKU);
        stockBefore = stock();
    }

    @AfterEach
    void tearDown() {
        jdbc.update("update product_variants set stock = 50 where sku = ?", SKU);
    }

    // ---- fix 4: amount mismatch ----

    @Test
    void amountMismatchIsHeldForReviewNotExpiredAndCanBeRefunded() {
        ShopOrder o = placeOrder(2);
        Payment p = startCheckout(o);

        paymentService.handlePaymentSucceeded(p.getProviderSessionId(), "pi_short", minor(p) - 100, p.getCurrency());
        assertThat(reload(o).getStatus()).isEqualTo(OrderStatus.PAYMENT_REVIEW);
        assertThat(reload(o).getAdminNote()).contains("支付金额不一致");

        // The expiry job must leave it alone: the money is real.
        expireNow(o);
        assertThat(reload(o).getStatus()).isEqualTo(OrderStatus.PAYMENT_REVIEW);
        assertThat(stock()).isEqualTo(stockBefore - 2);

        paymentService.refundByAdmin(o.getId());
        assertThat(reload(o).getStatus()).isEqualTo(OrderStatus.REFUNDED);
        assertThat(stock()).isEqualTo(stockBefore);
    }

    @Test
    void reviewedPaymentCanBeConfirmed() {
        ShopOrder o = placeOrder(1);
        Payment p = startCheckout(o);
        paymentService.handlePaymentSucceeded(p.getProviderSessionId(), "pi_over", minor(p) + 100, p.getCurrency());

        orderService.confirmPayment(o.getId());
        assertThat(reload(o).getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(stock()).isEqualTo(stockBefore - 1);
    }

    // ---- partial refunds made at the provider ----

    @Test
    void partialProviderRefundIsRecordedWithoutChangingStatusThenFullRefundCompletes() {
        ShopOrder o = placeOrder(2);
        Payment p = startCheckout(o);
        paymentService.handlePaymentSucceeded(p.getProviderSessionId(), "pi_partial", minor(p), p.getCurrency());

        paymentService.handleRefundedByProvider("pi_partial", 500, p.getCurrency(), false);
        // Same cumulative total again (redelivered / out-of-order event): no second note.
        paymentService.handleRefundedByProvider("pi_partial", 500, p.getCurrency(), false);
        assertThat(reload(o).getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(refunded(p)).isEqualByComparingTo("5.00");
        assertThat(reload(o).getAdminNote().split("部分退款", -1)).hasSize(2);
        assertThat(stock()).isEqualTo(stockBefore - 2);

        paymentService.handleRefundedByProvider("pi_partial", minor(p), p.getCurrency(), true);
        assertThat(reload(o).getStatus()).isEqualTo(OrderStatus.REFUNDED);
        assertThat(refunded(p)).isEqualByComparingTo(p.getAmount());
        assertThat(stock()).isEqualTo(stockBefore);
    }

    // ---- fix 5: concurrent success callbacks ----

    @Test
    void concurrentSuccessCallbacksMarkPaidOnceWithoutDuplicateAlert() throws Exception {
        ShopOrder o = placeOrder(1);
        Payment p = startCheckout(o);

        runConcurrently(4, () -> {
            paymentService.handlePaymentSucceeded(p.getProviderSessionId(), "pi_race", minor(p), p.getCurrency());
            return null;
        });

        ShopOrder after = reload(o);
        assertThat(after.getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(after.getAdminNote()).isNull();
    }

    // ---- fix 6: payment after cancellation ----

    @Test
    void paymentAfterCustomerCancellationGoesToReview() {
        ShopOrder o = placeOrder(2);
        Payment p = startCheckout(o);
        orderService.cancelByCustomer(o.getOrderNo(), o.getAccessToken());
        assertThat(stock()).isEqualTo(stockBefore);

        paymentService.handlePaymentSucceeded(p.getProviderSessionId(), "pi_late", minor(p), p.getCurrency());
        ShopOrder after = reload(o);
        assertThat(after.getStatus()).isEqualTo(OrderStatus.PAYMENT_REVIEW);
        assertThat(after.isStockReserved()).isTrue();
        assertThat(stock()).isEqualTo(stockBefore - 2);
    }

    @Test
    void latePaymentAfterTimeoutIsPaidWhenStockIsAvailable() {
        ShopOrder o = placeOrder(2);
        Payment p = startCheckout(o);
        expireNow(o);
        assertThat(reload(o).getStatus()).isEqualTo(OrderStatus.CANCELLED);

        paymentService.handlePaymentSucceeded(p.getProviderSessionId(), "pi_late", minor(p), p.getCurrency());
        assertThat(reload(o).getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(stock()).isEqualTo(stockBefore - 2);
    }

    @Test
    void latePaymentWithoutStockIsReviewedAndRefundDoesNotInflateStock() {
        ShopOrder o = placeOrder(2);
        Payment p = startCheckout(o);
        expireNow(o);
        jdbc.update("update product_variants set stock = 1 where sku = ?", SKU); // sold elsewhere meanwhile

        paymentService.handlePaymentSucceeded(p.getProviderSessionId(), "pi_late", minor(p), p.getCurrency());
        ShopOrder after = reload(o);
        assertThat(after.getStatus()).isEqualTo(OrderStatus.PAYMENT_REVIEW);
        assertThat(after.isStockReserved()).isFalse();
        assertThat(stock()).isEqualTo(1);

        assertThatThrownBy(() -> orderService.confirmPayment(o.getId())).isInstanceOf(BusinessException.class);
        paymentService.refundByAdmin(o.getId());
        assertThat(reload(o).getStatus()).isEqualTo(OrderStatus.REFUNDED);
        assertThat(stock()).isEqualTo(1);
    }

    // ---- fix 7: double submit of the checkout page ----

    @Test
    void doubleSubmittedCheckoutPlacesOneOrder() throws Exception {
        // Sessions live in PostgreSQL (Spring Session JDBC): carry the SESSION cookie like a browser does.
        Cookie session = mvc.perform(post("/cart/add").with(csrf())
                .param("variantId", String.valueOf(variantId)).param("quantity", "1"))
                .andReturn().getResponse().getCookie("SESSION");
        assertThat(session).isNotNull();
        var page = mvc.perform(get("/checkout").cookie(session)).andReturn();
        String token = ((CheckoutForm) page.getModelAndView().getModel().get("form")).getCheckoutToken();
        assertThat(token).isNotBlank();
        long ordersBefore = orders.count();

        List<String> redirects = runConcurrently(3, () -> mvc.perform(post("/checkout").cookie(session).with(csrf())
                        .param("checkoutToken", token)
                        .param("email", "double@example.com").param("fullName", "Double Click")
                        .param("line1", "1 Main St").param("city", "Austin")
                        .param("postalCode", "78701").param("country", "US"))
                .andReturn().getResponse().getRedirectedUrl());

        assertThat(orders.count()).isEqualTo(ordersBefore + 1);
        assertThat(stock()).isEqualTo(stockBefore - 1);
        // Every submit lands on the same payment page.
        assertThat(redirects).allMatch(url -> url != null && url.contains("/payment/mock/"));
        assertThat(redirects.stream().distinct()).hasSize(1);

        // No request wrote its stale copy of the cart back into the session.
        mvc.perform(get("/cart").cookie(session)).andExpect(result ->
                assertThat(((com.globalshop.cart.CartView) result.getModelAndView().getModel().get("cart")).isEmpty()).isTrue());

        // A stale page (token never issued) can't place an order either.
        String stale = mvc.perform(post("/checkout").cookie(session).with(csrf())
                        .param("checkoutToken", "not-issued")
                        .param("email", "double@example.com").param("fullName", "Double Click")
                        .param("line1", "1 Main St").param("city", "Austin")
                        .param("postalCode", "78701").param("country", "US"))
                .andReturn().getResponse().getRedirectedUrl();
        assertThat(stale).isEqualTo("/checkout");
        assertThat(orders.count()).isEqualTo(ordersBefore + 1);
    }

    // ---- helpers ----

    private ShopOrder placeOrder(int qty) {
        Cart cart = new Cart();
        cart.add(variantId, qty);
        CheckoutForm f = new CheckoutForm();
        f.setEmail("it@example.com");
        f.setFullName("Integration Test");
        f.setLine1("1 Main St");
        f.setCity("Austin");
        f.setPostalCode("78701");
        f.setCountry("US");
        return orderService.placeOrder(cart, f, null);
    }

    private Payment startCheckout(ShopOrder o) {
        paymentService.startCheckout(o.getOrderNo(), o.getAccessToken());
        return paymentService.paymentsOf(o.getId()).getFirst();
    }

    private static long minor(Payment p) {
        return Money.toMinorUnits(p.getAmount(), p.getCurrency());
    }

    private void expireNow(ShopOrder o) {
        jdbc.update("update orders set expires_at = now() - interval '1 minute' where id = ?", o.getId());
        orderService.cancelIfExpired(o.getId());
    }

    private ShopOrder reload(ShopOrder o) {
        return orders.findById(o.getId()).orElseThrow();
    }

    private java.math.BigDecimal refunded(Payment p) {
        return jdbc.queryForObject("select refunded_amount from payments where id = ?", java.math.BigDecimal.class, p.getId());
    }

    private int stock() {
        return jdbc.queryForObject("select stock from product_variants where sku = ?", Integer.class, SKU);
    }

    private static <T> List<T> runConcurrently(int n, Callable<T> task) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(n);
        try {
            CountDownLatch start = new CountDownLatch(1);
            List<Future<T>> futures = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return task.call();
                }));
            }
            start.countDown();
            List<T> results = new ArrayList<>();
            for (Future<T> f : futures) {
                results.add(f.get());
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }
}
