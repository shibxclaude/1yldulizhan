package com.globalshop.payment;

import java.math.BigDecimal;
import java.time.Instant;

import com.globalshop.common.BaseEntity;
import com.globalshop.order.ShopOrder;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** One checkout attempt with a payment provider (a Stripe Checkout Session, a mock session, ...). */
@Entity
@Table(name = "payments")
public class Payment extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id")
    private ShopOrder order;

    @Column(nullable = false)
    private String provider;

    @Column(name = "provider_session_id", nullable = false, unique = true)
    private String providerSessionId;

    @Column(name = "provider_payment_id")
    private String providerPaymentId;

    @Column(name = "checkout_url", columnDefinition = "text")
    private String checkoutUrl;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentStatus status = PaymentStatus.CREATED;

    @Column(name = "expires_at")
    private Instant expiresAt;

    /** Cumulative refunded amount; equals {@code amount} after a full refund. */
    @Column(name = "refunded_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal refundedAmount = BigDecimal.ZERO;

    protected Payment() {
    }

    public Payment(ShopOrder order, String provider, String providerSessionId, String checkoutUrl,
                   BigDecimal amount, String currency, Instant expiresAt) {
        this.order = order;
        this.provider = provider;
        this.providerSessionId = providerSessionId;
        this.checkoutUrl = checkoutUrl;
        this.amount = amount;
        this.currency = currency;
        this.expiresAt = expiresAt;
    }

    public ShopOrder getOrder() {
        return order;
    }

    public String getProvider() {
        return provider;
    }

    public String getProviderSessionId() {
        return providerSessionId;
    }

    public String getProviderPaymentId() {
        return providerPaymentId;
    }

    public void setProviderPaymentId(String providerPaymentId) {
        this.providerPaymentId = providerPaymentId;
    }

    public String getCheckoutUrl() {
        return checkoutUrl;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public void setStatus(PaymentStatus status) {
        this.status = status;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public BigDecimal getRefundedAmount() {
        return refundedAmount;
    }

    public void setRefundedAmount(BigDecimal refundedAmount) {
        this.refundedAmount = refundedAmount;
    }
}
