package com.globalshop.config;

import java.math.BigDecimal;
import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "shop")
public record ShopProperties(
        String name,
        String baseUrl,
        String currency,
        Shipping shipping,
        Order order,
        Admin admin,
        Storage storage,
        Payment payment) {

    public record Shipping(BigDecimal flatRate, BigDecimal freeThreshold) {
    }

    public record Order(Duration paymentTimeout) {
    }

    public record Admin(String email, String password) {
    }

    public record Storage(String dir) {
    }

    public record Payment(String provider, Stripe stripe) {
    }

    public record Stripe(String secretKey, String webhookSecret, String apiBase) {
    }

    /** Base URL without trailing slash. */
    public String publicUrl() {
        return baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }
}
