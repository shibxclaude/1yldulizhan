package com.globalshop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import com.globalshop.order.CheckoutForm;

import jakarta.servlet.http.Cookie;

/**
 * Many shoppers, each with their own session, check out the last units at the same moment through the real
 * HTTP flow (cart → checkout page → submit). Uses MER-GRY-M and MER-NVY-L, which only this class changes.
 */
class ConcurrentCheckoutTest extends PostgresIntegrationTest {

    private static final String SCARCE = "MER-GRY-M";
    private static final String PLENTY = "MER-NVY-L";
    private static final int SHOPPERS = 10;
    private static final int UNITS_LEFT = 3;
    private static final int PLENTY_STOCK = 50;

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void setStock() {
        jdbc.update("update product_variants set stock = ? where sku = ?", UNITS_LEFT, SCARCE);
        jdbc.update("update product_variants set stock = ? where sku = ?", PLENTY_STOCK, PLENTY);
    }

    @AfterEach
    void restoreStock() {
        jdbc.update("update product_variants set stock = 20 where sku = ?", SCARCE);
        jdbc.update("update product_variants set stock = 15 where sku = ?", PLENTY);
    }

    @Test
    void concurrentShoppersCannotOversellAndFailedOrdersLeaveNoTrace() throws Exception {
        String run = "race-" + System.nanoTime();
        long scarceId = variantId(SCARCE);
        long plentyId = variantId(PLENTY);

        // Every shopper wants one of the last units; every other shopper also has a second, plentiful line,
        // which must be put back when the scarce line fails (whole order rolls back).
        List<Callable<String>> submits = new ArrayList<>();
        for (int i = 0; i < SHOPPERS; i++) {
            Cookie session = addToCart(null, scarceId);
            if (i % 2 == 0) {
                addToCart(session, plentyId);
            }
            String token = checkoutToken(session);
            String email = run + "-" + i + "@example.com";
            submits.add(() -> mvc.perform(post("/checkout").cookie(session).with(csrf())
                            .param("checkoutToken", token)
                            .param("email", email).param("fullName", "Race Shopper")
                            .param("line1", "1 Main St").param("city", "Austin")
                            .param("postalCode", "78701").param("country", "US"))
                    .andReturn().getResponse().getRedirectedUrl());
        }

        List<String> redirects = Concurrently.run(submits);

        long paid = redirects.stream().filter(u -> u != null && u.contains("/payment/mock/")).count();
        long refused = redirects.stream().filter("/cart"::equals).count();
        assertThat(paid).as("orders placed").isEqualTo(UNITS_LEFT);
        assertThat(refused).as("shoppers sent back to the cart").isEqualTo(SHOPPERS - UNITS_LEFT);

        assertThat(stock(SCARCE)).isZero();
        assertThat(count("select count(*) from orders where email like ?", run + "-%")).isEqualTo(UNITS_LEFT);
        assertThat(count("""
                select coalesce(sum(i.quantity), 0) from order_items i join orders o on o.id = i.order_id
                where o.email like ? and i.sku = ?""", run + "-%", SCARCE)).isEqualTo(UNITS_LEFT);
        // The plentiful line only left the warehouse for orders that were actually placed.
        long plentySold = count("""
                select coalesce(sum(i.quantity), 0) from order_items i join orders o on o.id = i.order_id
                where o.email like ? and i.sku = ?""", run + "-%", PLENTY);
        assertThat(stock(PLENTY)).isEqualTo(PLENTY_STOCK - plentySold);
    }

    private Cookie addToCart(Cookie session, long variantId) throws Exception {
        var request = post("/cart/add").with(csrf()).param("variantId", String.valueOf(variantId)).param("quantity", "1");
        if (session != null) {
            request.cookie(session);
        }
        var response = mvc.perform(request).andReturn().getResponse();
        assertThat(response.getRedirectedUrl()).isEqualTo("/cart");
        Cookie issued = response.getCookie("SESSION");
        return session != null ? session : issued;
    }

    private String checkoutToken(Cookie session) throws Exception {
        var page = mvc.perform(get("/checkout").cookie(session)).andReturn();
        String token = ((CheckoutForm) page.getModelAndView().getModel().get("form")).getCheckoutToken();
        assertThat(token).isNotBlank();
        return token;
    }

    private long variantId(String sku) {
        return jdbc.queryForObject("select id from product_variants where sku = ?", Long.class, sku);
    }

    private int stock(String sku) {
        return jdbc.queryForObject("select stock from product_variants where sku = ?", Integer.class, sku);
    }

    private long count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Long.class, args);
    }
}
