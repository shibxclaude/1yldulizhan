package com.globalshop.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * shop.policies.*: facts the storefront's returns and privacy pages state as promises to customers.
 *
 * @param supportEmail     where customers send returns, cancellations and privacy requests (SHOP_SUPPORT_EMAIL)
 * @param returnWindowDays days after delivery in which an item can be returned (RETURN_WINDOW_DAYS); at least the
 *                         EU's 14-day right of withdrawal
 */
@ConfigurationProperties(prefix = "shop.policies")
public record PolicySettings(String supportEmail, Integer returnWindowDays) {

    public static final int EU_WITHDRAWAL_DAYS = 14;

    public PolicySettings {
        if (supportEmail != null && supportEmail.isBlank()) {
            supportEmail = null;
        }
        if (supportEmail != null && !supportEmail.contains("@")) {
            throw new IllegalStateException("SHOP_SUPPORT_EMAIL '" + supportEmail + "' is not an email address");
        }
        if (returnWindowDays == null) {
            returnWindowDays = 30;
        }
        if (returnWindowDays < EU_WITHDRAWAL_DAYS || returnWindowDays > 365) {
            throw new IllegalStateException("RETURN_WINDOW_DAYS must be between " + EU_WITHDRAWAL_DAYS
                    + " (EU right of withdrawal) and 365, got " + returnWindowDays);
        }
    }
}
