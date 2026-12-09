package com.globalshop.cart;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Duration;

import org.junit.jupiter.api.Test;

import com.globalshop.config.ShopProperties;

class CartTest {

    @Test
    void mergesAndCapsQuantities() {
        Cart cart = new Cart();
        cart.add(1L, 2);
        cart.add(1L, 3);
        cart.add(2L, 1);
        assertThat(cart.getItems()).containsEntry(1L, 5).containsEntry(2L, 1);
        assertThat(cart.getTotalQuantity()).isEqualTo(6);

        cart.add(1L, 500);
        assertThat(cart.getItems().get(1L)).isEqualTo(Cart.MAX_QTY_PER_LINE);
    }

    @Test
    void updateToZeroRemovesLine() {
        Cart cart = new Cart();
        cart.add(1L, 2);
        cart.update(1L, 0);
        assertThat(cart.isEmpty()).isTrue();
        cart.update(9L, 3); // unknown lines are not created by update
        assertThat(cart.isEmpty()).isTrue();
    }

    @Test
    void shippingIsFreeAboveThreshold() {
        var props = new ShopProperties("Shop", "http://localhost", "USD",
                new ShopProperties.Shipping(new BigDecimal("8.00"), new BigDecimal("99.00")),
                new ShopProperties.Order(Duration.ofMinutes(35)), null, null,
                new ShopProperties.Payment("mock", null), null);
        var calc = new ShippingCalculator(props);
        assertThat(calc.fee(new BigDecimal("0"))).isEqualByComparingTo("0");
        assertThat(calc.fee(new BigDecimal("50.00"))).isEqualByComparingTo("8.00");
        assertThat(calc.fee(new BigDecimal("99.00"))).isEqualByComparingTo("0");
    }
}
