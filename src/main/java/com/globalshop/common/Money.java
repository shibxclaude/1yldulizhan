package com.globalshop.common;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.Set;

/** Conversions between decimal amounts and payment-provider minor units (cents). */
public final class Money {

    /** Currencies Stripe treats as zero-decimal. */
    private static final Set<String> ZERO_DECIMAL = Set.of(
            "BIF", "CLP", "DJF", "GNF", "JPY", "KMF", "KRW", "MGA",
            "PYG", "RWF", "UGX", "VND", "VUV", "XAF", "XOF", "XPF");

    private Money() {
    }

    public static int scale(String currency) {
        return ZERO_DECIMAL.contains(currency.toUpperCase(Locale.ROOT)) ? 0 : 2;
    }

    public static long toMinorUnits(BigDecimal amount, String currency) {
        int scale = scale(currency);
        return amount.setScale(scale, RoundingMode.HALF_UP).movePointRight(scale).longValueExact();
    }

    public static BigDecimal fromMinorUnits(long minor, String currency) {
        int scale = scale(currency);
        return BigDecimal.valueOf(minor).movePointLeft(scale).setScale(2, RoundingMode.UNNECESSARY);
    }
}
