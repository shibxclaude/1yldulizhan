package com.globalshop.cart;

import java.math.BigDecimal;

import org.springframework.stereotype.Component;

import com.globalshop.config.ShopProperties;

/** Flat-rate shipping with a free-shipping threshold. Replace with zone/weight rules as needed. */
@Component
public class ShippingCalculator {

    private final BigDecimal flatRate;
    private final BigDecimal freeThreshold;

    public ShippingCalculator(ShopProperties props) {
        this.flatRate = props.shipping().flatRate();
        this.freeThreshold = props.shipping().freeThreshold();
    }

    public BigDecimal fee(BigDecimal subtotal) {
        if (subtotal.signum() <= 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        if (freeThreshold != null && freeThreshold.signum() > 0 && subtotal.compareTo(freeThreshold) >= 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        return flatRate.setScale(2);
    }

    public BigDecimal getFreeThreshold() {
        return freeThreshold;
    }
}
