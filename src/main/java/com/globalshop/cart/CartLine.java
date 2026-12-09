package com.globalshop.cart;

import java.math.BigDecimal;

public record CartLine(
        Long variantId,
        Long productId,
        String productName,
        String productSlug,
        String variantTitle,
        String sku,
        String imageUrl,
        BigDecimal unitPrice,
        int quantity,
        int stock,
        boolean available) {

    public BigDecimal lineTotal() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }

    public String displayName() {
        return "Default".equals(variantTitle) ? productName : productName + " (" + variantTitle + ")";
    }
}
