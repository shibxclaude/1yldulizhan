package com.globalshop.payment;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.globalshop.common.BusinessException;
import com.globalshop.common.Money;
import com.globalshop.config.ShopProperties;
import com.globalshop.order.OrderItem;
import com.globalshop.order.ShopOrder;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Stripe Checkout via the REST API (form-encoded). Using the HTTP API directly keeps the
 * dependency surface small; swap for stripe-java if you prefer typed models.
 */
@Component
@ConditionalOnProperty(name = "shop.payment.provider", havingValue = "stripe")
public class StripePaymentGateway implements PaymentGateway {

    private static final Logger log = LoggerFactory.getLogger(StripePaymentGateway.class);
    /** Stripe requires expires_at to be at least 30 minutes in the future. */
    private static final Duration SESSION_TTL = Duration.ofMinutes(31);

    private final RestClient rest;
    private final ObjectMapper json;
    private final ShopProperties props;

    public StripePaymentGateway(ShopProperties props, ObjectMapper json) {
        var stripe = props.payment().stripe();
        if (stripe == null || !StringUtils.hasText(stripe.secretKey())) {
            throw new IllegalStateException("shop.payment.stripe.secret-key (STRIPE_SECRET_KEY) is required when provider=stripe");
        }
        if (!StringUtils.hasText(stripe.webhookSecret())) {
            throw new IllegalStateException("shop.payment.stripe.webhook-secret (STRIPE_WEBHOOK_SECRET) is required when provider=stripe");
        }
        String apiBase = StringUtils.hasText(stripe.apiBase()) ? stripe.apiBase() : "https://api.stripe.com";
        this.rest = RestClient.builder()
                .baseUrl(apiBase)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + stripe.secretKey())
                .build();
        this.json = json;
        this.props = props;
    }

    @Override
    public String provider() {
        return "stripe";
    }

    @Override
    public CheckoutSession createCheckout(ShopOrder order, String successUrl, String cancelUrl, String idempotencyKey) {
        String currency = order.getCurrency().toLowerCase(Locale.ROOT);
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("mode", "payment");
        form.add("success_url", successUrl);
        form.add("cancel_url", cancelUrl);
        form.add("customer_email", order.getEmail());
        form.add("client_reference_id", order.getOrderNo());
        form.add("metadata[order_no]", order.getOrderNo());
        form.add("payment_intent_data[metadata][order_no]", order.getOrderNo());
        form.add("expires_at", String.valueOf(Instant.now().plus(SESSION_TTL).getEpochSecond()));

        int i = 0;
        for (OrderItem item : order.getItems()) {
            String p = "line_items[" + i++ + "]";
            form.add(p + "[quantity]", String.valueOf(item.getQuantity()));
            form.add(p + "[price_data][currency]", currency);
            form.add(p + "[price_data][unit_amount]", String.valueOf(Money.toMinorUnits(item.getUnitPrice(), currency)));
            form.add(p + "[price_data][product_data][name]", item.getDisplayName());
            String image = absoluteImageUrl(item.getImageUrl());
            if (image != null) {
                form.add(p + "[price_data][product_data][images][0]", image);
            }
        }
        if (order.getShippingFee().signum() > 0) {
            String s = "shipping_options[0][shipping_rate_data]";
            form.add(s + "[type]", "fixed_amount");
            form.add(s + "[display_name]", "Standard shipping");
            form.add(s + "[fixed_amount][amount]", String.valueOf(Money.toMinorUnits(order.getShippingFee(), currency)));
            form.add(s + "[fixed_amount][currency]", currency);
        }

        JsonNode session = post("/v1/checkout/sessions", form, idempotencyKey);
        return new CheckoutSession(
                session.path("id").asString(),
                session.path("url").asString(),
                Instant.ofEpochSecond(session.path("expires_at").asLong()));
    }

    @Override
    public void expireCheckout(String sessionId) {
        try {
            post("/v1/checkout/sessions/" + sessionId + "/expire", new LinkedMultiValueMap<>(), null);
        } catch (BusinessException e) {
            // Already completed or expired: nothing to do.
            log.debug("Expire session {} ignored: {}", sessionId, e.getMessage());
        }
    }

    @Override
    public void refund(Payment payment) {
        if (!StringUtils.hasText(payment.getProviderPaymentId())) {
            throw new BusinessException("缺少 PaymentIntent，无法退款");
        }
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("payment_intent", payment.getProviderPaymentId());
        form.add("metadata[order_no]", payment.getOrder().getOrderNo());
        post("/v1/refunds", form, "refund-" + payment.getId());
    }

    private JsonNode post(String path, MultiValueMap<String, String> form, String idempotencyKey) {
        try {
            String body = rest.post()
                    .uri(path)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .headers(h -> {
                        if (idempotencyKey != null) {
                            h.set("Idempotency-Key", idempotencyKey);
                        }
                    })
                    .body(form)
                    .retrieve()
                    .body(String.class);
            return json.readTree(body);
        } catch (RestClientResponseException e) {
            log.error("Stripe {} failed: {} {}", path, e.getStatusCode(), e.getResponseBodyAsString());
            throw new BusinessException("Payment provider error. Please try again in a moment.");
        } catch (RestClientException e) {
            log.error("Stripe {} unreachable", path, e);
            throw new BusinessException("Payment provider is unreachable. Please try again in a moment.");
        }
    }

    private String absoluteImageUrl(String url) {
        if (url == null) {
            return null;
        }
        if (url.startsWith("https://")) {
            return url;
        }
        String base = props.publicUrl();
        return url.startsWith("/") && base.startsWith("https://") ? base + url : null;
    }
}
