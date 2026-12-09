package com.globalshop.payment;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.globalshop.config.ShopProperties;
import com.globalshop.order.ShopOrder;

/** Local development gateway: shows a fake "pay" page instead of a real provider. Never enable in production. */
@Component
@ConditionalOnProperty(name = "shop.payment.provider", havingValue = "mock", matchIfMissing = true)
public class MockPaymentGateway implements PaymentGateway {

    private final ShopProperties props;

    public MockPaymentGateway(ShopProperties props) {
        this.props = props;
    }

    @Override
    public String provider() {
        return "mock";
    }

    @Override
    public CheckoutSession createCheckout(ShopOrder order, String successUrl, String cancelUrl, String idempotencyKey) {
        String id = "mock_cs_" + UUID.randomUUID().toString().replace("-", "");
        return new CheckoutSession(id, props.publicUrl() + "/payment/mock/" + id,
                Instant.now().plus(Duration.ofMinutes(30)));
    }

    @Override
    public void expireCheckout(String sessionId) {
        // nothing to do
    }

    @Override
    public void refund(Payment payment) {
        // pretend it worked
    }
}
