package com.globalshop.notify;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * shop.mail.*: sender identity for customer emails. The SMTP server itself is spring.mail.* (MAIL_HOST etc.);
 * without MAIL_HOST emails are written to the log instead of sent.
 */
@ConfigurationProperties(prefix = "shop.mail")
public record MailSettings(String from, String replyTo) {

    public MailSettings {
        if (from == null || from.isBlank()) {
            from = "no-reply@localhost";
        }
        if (replyTo != null && replyTo.isBlank()) {
            replyTo = null;
        }
    }
}
