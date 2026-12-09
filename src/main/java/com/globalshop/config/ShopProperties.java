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

    public ShopProperties {
        String provider = payment == null ? null : payment.provider();
        if (provider == null || provider.isBlank()) {
            throw new IllegalStateException(
                    "PAYMENT_PROVIDER (shop.payment.provider) must be set explicitly: stripe in production, mock for local development");
        }
        if (!provider.equals("mock") && !provider.equals("stripe")) {
            throw new IllegalStateException("Unknown PAYMENT_PROVIDER '" + provider + "': use mock or stripe");
        }
        // A public https site with the mock gateway would let anyone mark orders as paid.
        if (provider.equals("mock") && baseUrl != null && baseUrl.startsWith("https://")) {
            throw new IllegalStateException(
                    "PAYMENT_PROVIDER=mock is refused because SHOP_BASE_URL is https (" + baseUrl + "); use stripe");
        }
    }

    /** Base URL without trailing slash. */
    public String publicUrl() {
        return baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }
}
