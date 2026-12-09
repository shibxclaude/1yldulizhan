package com.globalshop.cart;

import java.math.BigDecimal;
import java.util.List;

public record CartView(
        List<CartLine> lines,
        BigDecimal subtotal,
        BigDecimal shipping,
        BigDecimal total,
        String currency,
        List<String> warnings) {

    public boolean isEmpty() {
        return lines.isEmpty();
    }

    public boolean isCheckoutAllowed() {
        return !lines.isEmpty() && warnings.isEmpty();
    }
}
