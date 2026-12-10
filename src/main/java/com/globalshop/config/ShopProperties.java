package com.globalshop.config;

import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.ZoneId;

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
        Payment payment,
        String timezone) {

    public record Shipping(BigDecimal flatRate, BigDecimal freeThreshold) {
    }

    public record Order(Duration paymentTimeout) {
    }

    public record Admin(String email, String password) {
    }

    /** type: local (files under dir, served at /uploads/) or s3 (see shop.storage.s3, {@code S3Settings}). */
    public record Storage(String type, String dir) {

        public Storage {
            if (type == null || type.isBlank()) {
                type = "local";
            }
            if (!type.equals("local") && !type.equals("s3")) {
                throw new IllegalStateException("Unknown STORAGE_TYPE '" + type + "': use local or s3");
            }
        }

        public boolean isS3() {
            return type.equals("s3");
        }
    }

    public record Payment(String provider, Stripe stripe) {
    }

    public record Stripe(String secretKey, String webhookSecret, String apiBase) {
    }

    public ShopProperties {
        if (timezone == null || timezone.isBlank()) {
            timezone = "UTC";
        }
        try {
            ZoneId.of(timezone);
        } catch (DateTimeException e) {
            throw new IllegalStateException("Unknown SHOP_TIMEZONE '" + timezone + "': use an IANA zone such as Asia/Shanghai", e);
        }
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

    /** The shop's business time zone: the admin console's dates and the dashboard's "today" use it. */
    public ZoneId zone() {
        return ZoneId.of(timezone);
    }

    /** Base URL without trailing slash. */
    public String publicUrl() {
        return baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }
}
