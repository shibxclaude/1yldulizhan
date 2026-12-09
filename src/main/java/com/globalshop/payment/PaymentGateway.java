package com.globalshop.payment;

import java.time.Instant;

import com.globalshop.order.ShopOrder;

/** Abstraction over a hosted-checkout payment provider. Add PayPal etc. by implementing this. */
public interface PaymentGateway {

    String provider();

    /** Creates a hosted checkout page for the order and returns where to send the shopper. */
    CheckoutSession createCheckout(ShopOrder order, String successUrl, String cancelUrl, String idempotencyKey);

    /** Best effort: closes an open checkout so it can no longer be paid. */
    void expireCheckout(String sessionId);

    /** Fully refunds a captured payment. Throws on failure. */
    void refund(Payment payment);

    record CheckoutSession(String sessionId, String redirectUrl, Instant expiresAt) {
    }
}
