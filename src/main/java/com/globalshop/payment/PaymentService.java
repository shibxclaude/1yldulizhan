package com.globalshop.payment;

import java.math.BigDecimal;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.globalshop.common.BusinessException;
import com.globalshop.common.Money;
import com.globalshop.common.NotFoundException;
import com.globalshop.config.ShopProperties;
import com.globalshop.order.OrderCancelledEvent;
import com.globalshop.order.OrderRepository;
import com.globalshop.order.OrderService;
import com.globalshop.order.OrderStatus;
import com.globalshop.order.ShopOrder;

import jakarta.persistence.EntityManager;

@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final PaymentGateway gateway;
    private final PaymentRepository payments;
    private final PaymentEventRepository paymentEvents;
    private final OrderRepository orders;
    private final OrderService orderService;
    private final ShopProperties props;
    private final EntityManager entityManager;

    public PaymentService(PaymentGateway gateway, PaymentRepository payments, PaymentEventRepository paymentEvents,
                          OrderRepository orders, OrderService orderService, ShopProperties props,
                          EntityManager entityManager) {
        this.entityManager = entityManager;
        this.gateway = gateway;
        this.payments = payments;
        this.paymentEvents = paymentEvents;
        this.orders = orders;
        this.orderService = orderService;
        this.props = props;
    }

    public String providerName() {
        return gateway.provider();
    }

    /**
     * Returns the URL of a hosted checkout page for an unpaid order. Reuses a still-open session
     * so a double click never creates two payable sessions.
     */
    @Transactional
    public String startCheckout(String orderNo, String token) {
        ShopOrder order = orders.findForUpdateByOrderNo(orderNo).orElseThrow(() -> new NotFoundException("Order not found"));
        if (!OrderService.tokenMatches(order, token)) {
            throw new NotFoundException("Order not found");
        }
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new BusinessException("This order can no longer be paid.");
        }
        Instant now = Instant.now();
        var open = payments.findFirstByOrderIdAndStatusOrderByIdDesc(order.getId(), PaymentStatus.CREATED);
        if (open.isPresent() && open.get().getCheckoutUrl() != null && open.get().getExpiresAt() != null
                && open.get().getExpiresAt().isAfter(now.plus(Duration.ofMinutes(5)))) {
            return open.get().getCheckoutUrl();
        }

        String orderUrl = orderUrl(order);
        long attempt = payments.countByOrderId(order.getId()) + 1;
        var session = gateway.createCheckout(order, orderUrl + "&paid=1", orderUrl,
                "checkout-" + order.getOrderNo() + "-" + attempt);
        payments.save(new Payment(order, gateway.provider(), session.sessionId(), session.redirectUrl(),
                order.getTotal(), order.getCurrency(), session.expiresAt()));

        // Keep the order (and its reserved stock) alive while the checkout page can still be paid.
        Instant keepUntil = session.expiresAt().plus(Duration.ofMinutes(2));
        if (order.getExpiresAt().isBefore(keepUntil)) {
            order.setExpiresAt(keepUntil);
        }
        return session.redirectUrl();
    }

    public String orderUrl(ShopOrder order) {
        return props.publicUrl() + "/orders/" + order.getOrderNo() + "?token=" + order.getAccessToken();
    }

    @Transactional(readOnly = true)
    public Payment findBySession(String sessionId) {
        return payments.findByProviderSessionId(sessionId).orElseThrow(() -> new NotFoundException("Payment not found"));
    }

    @Transactional(readOnly = true)
    public List<Payment> paymentsOf(Long orderId) {
        return payments.findByOrderIdOrderByIdDesc(orderId);
    }

    /** Records a webhook event id; returns false when it was already processed. Must run in the handler's transaction. */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean registerEvent(String provider, String eventId, String eventType) {
        if (paymentEvents.existsByProviderAndEventId(provider, eventId)) {
            return false;
        }
        paymentEvents.saveAndFlush(new PaymentEvent(provider, eventId, eventType));
        return true;
    }

    /**
     * Money captured for a checkout session. Idempotent, also under concurrent calls: the order row is
     * locked first and the payment is re-read after that, so a second caller sees SUCCEEDED and stops.
     */
    @Transactional
    public void handlePaymentSucceeded(String sessionId, String providerPaymentId, long amountMinor, String currency) {
        Long orderId = payments.findOrderIdByProviderSessionId(sessionId).orElse(null);
        if (orderId == null) {
            log.warn("Payment succeeded for unknown session {}", sessionId);
            return;
        }
        ShopOrder order = lockOrder(orderId);
        Payment payment = fresh(payments.findByProviderSessionId(sessionId).orElseThrow());
        if (payment.getStatus() == PaymentStatus.SUCCEEDED || payment.getStatus() == PaymentStatus.REFUNDED) {
            return;
        }

        long expected = Money.toMinorUnits(payment.getAmount(), payment.getCurrency());
        payment.setProviderPaymentId(providerPaymentId);
        payment.setStatus(PaymentStatus.SUCCEEDED);
        if (expected != amountMinor || !payment.getCurrency().equalsIgnoreCase(currency)) {
            orderService.onPaymentMismatch(order, "应付 " + expected + " " + payment.getCurrency()
                    + "，实付 " + amountMinor + " " + currency + "（" + providerPaymentId + "，单位为最小货币单位）");
            return;
        }
        orderService.onPaymentSucceeded(order, providerPaymentId);
    }

    @Transactional
    public void handleCheckoutClosed(String sessionId, PaymentStatus newStatus) {
        payments.findByProviderSessionId(sessionId).ifPresent(p -> {
            if (p.getStatus() == PaymentStatus.CREATED) {
                p.setStatus(newStatus);
            }
        });
    }

    /**
     * A refund made outside the admin console (e.g. in the Stripe dashboard). {@code amountRefundedMinor} is
     * Stripe's cumulative total for the charge. A partial refund is recorded on the payment and noted on the
     * order, but leaves the order status alone; only a full refund moves the order to REFUNDED.
     */
    @Transactional
    public void handleRefundedByProvider(String providerPaymentId, long amountRefundedMinor, String currency,
                                         boolean fullyRefunded) {
        payments.findFirstByProviderPaymentId(providerPaymentId).ifPresent(found -> {
            ShopOrder order = lockOrder(found.getOrder().getId());
            Payment p = fresh(found);
            if (p.getStatus() != PaymentStatus.SUCCEEDED) {
                return;
            }
            BigDecimal refunded = currency == null || currency.isBlank() || !p.getCurrency().equalsIgnoreCase(currency)
                    ? null : Money.fromMinorUnits(amountRefundedMinor, p.getCurrency());
            if (fullyRefunded) {
                p.setRefundedAmount(p.getAmount());
                p.setStatus(PaymentStatus.REFUNDED);
                orderService.onRefunded(order);
                return;
            }
            // Events can arrive out of order; the cumulative total only ever grows.
            if (refunded == null || refunded.compareTo(p.getRefundedAmount()) <= 0) {
                return;
            }
            p.setRefundedAmount(refunded);
            order.appendAdminNote("[系统] 支付通道部分退款：累计已退 %s %s / 实付 %s %s，订单状态未变；如需整单退款请在后台操作"
                    .formatted(refunded.toPlainString(), p.getCurrency(), p.getAmount().toPlainString(), p.getCurrency()));
            log.info("Order {} partially refunded by provider: {} of {}", order.getOrderNo(), refunded, p.getAmount());
        });
    }

    /** Full refund initiated from the admin console. */
    @Transactional
    public void refundByAdmin(Long orderId) {
        ShopOrder order = fresh(orders.findForUpdateById(orderId).orElseThrow(() -> new NotFoundException("订单不存在")));
        if (!order.getStatus().isRefundable()) {
            throw new BusinessException("当前状态不能退款");
        }
        Payment payment = payments.findFirstByOrderIdAndStatusOrderByIdDesc(orderId, PaymentStatus.SUCCEEDED)
                .orElseThrow(() -> new BusinessException("找不到成功的支付记录"));
        gateway.refund(payment);
        payment.setRefundedAmount(payment.getAmount());
        payment.setStatus(PaymentStatus.REFUNDED);
        orderService.onRefunded(order);
        log.info("Order {} refunded by admin", order.getOrderNo());
    }

    /** Locks the order row and returns it with its current state, even if it was loaded earlier in this request. */
    private ShopOrder lockOrder(Long orderId) {
        return fresh(orders.findForUpdateById(orderId).orElseThrow());
    }

    /**
     * With open-in-view the persistence context lives for the whole request, so an entity read before a lock
     * was taken (e.g. by the mock payment page) would be returned stale. Re-read it from the database.
     */
    private <T> T fresh(T entity) {
        entityManager.refresh(entity);
        return entity;
    }

    /** After an order is cancelled, close any checkout page still open for it. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onOrderCancelled(OrderCancelledEvent event) {
        for (Payment p : payments.findByOrderIdAndStatus(event.orderId(), PaymentStatus.CREATED)) {
            try {
                gateway.expireCheckout(p.getProviderSessionId());
                p.setStatus(PaymentStatus.EXPIRED);
            } catch (RuntimeException e) {
                log.warn("Could not expire checkout session {}", p.getProviderSessionId(), e);
            }
        }
    }
}
