package com.globalshop.web.payment;

import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import com.globalshop.config.ShopProperties;
import com.globalshop.payment.StripeSignatureVerifier;
import com.globalshop.payment.StripeWebhookHandler;

import tools.jackson.databind.ObjectMapper;

/**
 * Stripe webhook endpoint. Configure in Stripe Dashboard → Developers → Webhooks:
 * {@code https://your-domain/payment/webhook/stripe} with events
 * checkout.session.completed, checkout.session.async_payment_succeeded,
 * checkout.session.async_payment_failed, checkout.session.expired, charge.refunded.
 */
@RestController
@ConditionalOnProperty(name = "shop.payment.provider", havingValue = "stripe")
public class StripeWebhookController {

    private static final Logger log = LoggerFactory.getLogger(StripeWebhookController.class);
    private static final long TOLERANCE_SECONDS = 300;

    private final StripeWebhookHandler handler;
    private final ObjectMapper json;
    private final String webhookSecret;

    public StripeWebhookController(StripeWebhookHandler handler, ObjectMapper json, ShopProperties props) {
        this.handler = handler;
        this.json = json;
        this.webhookSecret = props.payment().stripe().webhookSecret();
    }

    @PostMapping("/payment/webhook/stripe")
    public ResponseEntity<String> receive(@RequestBody String payload,
                                          @RequestHeader(name = "Stripe-Signature", required = false) String signature) {
        if (!StripeSignatureVerifier.verify(payload, signature, webhookSecret, TOLERANCE_SECONDS, Instant.now())) {
            log.warn("Rejected Stripe webhook with invalid signature");
            return ResponseEntity.badRequest().body("invalid signature");
        }
        // Exceptions propagate as 500 so Stripe retries the delivery.
        handler.handle(json.readTree(payload));
        return ResponseEntity.ok("ok");
    }
}
