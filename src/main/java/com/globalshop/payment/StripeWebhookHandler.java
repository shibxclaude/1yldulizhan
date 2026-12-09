package com.globalshop.payment;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.JsonNode;

/** Applies a verified Stripe event. Event registration and its effects commit atomically. */
@Component
@ConditionalOnProperty(name = "shop.payment.provider", havingValue = "stripe")
public class StripeWebhookHandler {

    private static final Logger log = LoggerFactory.getLogger(StripeWebhookHandler.class);

    private final PaymentService paymentService;

    public StripeWebhookHandler(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @Transactional
    public void handle(JsonNode event) {
        String eventId = event.path("id").asString();
        String type = event.path("type").asString();
        JsonNode obj = event.path("data").path("object");

        if (!paymentService.registerEvent("stripe", eventId, type)) {
            log.debug("Duplicate Stripe event {} ignored", eventId);
            return;
        }

        switch (type) {
            case "checkout.session.completed", "checkout.session.async_payment_succeeded" -> {
                // For delayed methods (e.g. bank debits) "completed" arrives with payment_status=unpaid;
                // the money is confirmed later by async_payment_succeeded.
                if ("paid".equals(obj.path("payment_status").asString())) {
                    paymentService.handlePaymentSucceeded(
                            obj.path("id").asString(),
                            obj.path("payment_intent").asString(),
                            obj.path("amount_total").asLong(),
                            obj.path("currency").asString());
                }
            }
            case "checkout.session.async_payment_failed" ->
                    paymentService.handleCheckoutClosed(obj.path("id").asString(), PaymentStatus.FAILED);
            case "checkout.session.expired" ->
                    paymentService.handleCheckoutClosed(obj.path("id").asString(), PaymentStatus.EXPIRED);
            // Sent for full and partial refunds; amount_refunded is the charge's cumulative total.
            case "charge.refunded" -> paymentService.handleRefundedByProvider(
                    obj.path("payment_intent").asString(),
                    obj.path("amount_refunded").asLong(),
                    obj.path("currency").asString(),
                    obj.path("refunded").asBoolean());
            default -> log.debug("Unhandled Stripe event type {}", type);
        }
    }
}
