package com.globalshop;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import com.globalshop.cart.Cart;
import com.globalshop.common.Money;
import com.globalshop.notify.OrderEmailJob;
import com.globalshop.order.CheckoutForm;
import com.globalshop.order.OrderService;
import com.globalshop.order.ShopOrder;
import com.globalshop.payment.Payment;
import com.globalshop.payment.PaymentService;

/** Without MAIL_HOST (the shared test configuration) emails are logged and marked SKIPPED, never lost silently. */
class OrderEmailNotConfiguredTest extends PostgresIntegrationTest {

    @Autowired OrderService orderService;
    @Autowired PaymentService paymentService;
    @Autowired OrderEmailJob job;
    @Autowired JdbcTemplate jdbc;

    @Test
    void emailIsMarkedSkippedWhenNoMailServerIsConfigured() {
        jdbc.update("update product_variants set stock = 100 where sku = 'TOTE-NAT'");
        Cart cart = new Cart();
        cart.add(jdbc.queryForObject("select id from product_variants where sku = 'TOTE-NAT'", Long.class), 1);
        CheckoutForm f = new CheckoutForm();
        f.setEmail("nomail-" + System.nanoTime() + "@example.com");
        f.setFullName("No Mail");
        f.setLine1("1 Main St");
        f.setCity("Austin");
        f.setPostalCode("78701");
        f.setCountry("US");
        ShopOrder o = orderService.placeOrder(cart, f, null);
        paymentService.startCheckout(o.getOrderNo(), o.getAccessToken());
        Payment p = paymentService.paymentsOf(o.getId()).getFirst();
        paymentService.handlePaymentSucceeded(p.getProviderSessionId(), "pi_nomail",
                Money.toMinorUnits(p.getAmount(), p.getCurrency()), p.getCurrency());

        // Other test classes leave queued emails behind; each run handles a batch, oldest first.
        for (int i = 0; i < 20 && "PENDING".equals(jdbc.queryForObject(
                "select status from order_emails where order_id = ?", String.class, o.getId())); i++) {
            job.run();
        }

        var row = jdbc.queryForMap("select status, last_error from order_emails where order_id = ?", o.getId());
        assertThat(row.get("status")).isEqualTo("SKIPPED");
        assertThat((String) row.get("last_error")).contains("MAIL_HOST");
    }
}
