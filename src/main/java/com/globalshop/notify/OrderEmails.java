package com.globalshop.notify;

import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.globalshop.common.BusinessException;
import com.globalshop.common.NotFoundException;
import com.globalshop.order.ShopOrder;

/** Customer emails about an order: queued with the order change, delivered by {@link OrderEmailJob}. */
@Service
public class OrderEmails {

    private final OrderEmailRepository emails;

    public OrderEmails(OrderEmailRepository emails) {
        this.emails = emails;
    }

    /**
     * Queues an email in the caller's transaction, so it exists exactly when the order change commits.
     * A second call for the same order and kind does nothing.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueue(ShopOrder order, OrderEmailKind kind) {
        emails.enqueue(order.getId(), kind.name(), order.getEmail());
    }

    @Transactional(readOnly = true)
    public List<OrderEmail> ofOrder(Long orderId) {
        return emails.findByOrderIdOrderByIdAsc(orderId);
    }

    /** Count of emails that gave up after every retry, plus the most recent orders affected. */
    public record FailedEmails(long count, List<OrderEmailRepository.FailedOrder> recentOrders) {
    }

    @Transactional(readOnly = true)
    public FailedEmails failedOrders(int limit) {
        long count = emails.countByStatus(OrderEmailStatus.FAILED);
        return new FailedEmails(count, count == 0 ? List.of() : emails.findOrdersWithFailedEmails(limit));
    }

    /** Admin: send a failed or unsent email again (picked up by the next job run). */
    @Transactional
    public void resend(Long orderId, Long emailId) {
        OrderEmail email = emails.findById(emailId)
                .filter(e -> e.getOrderId().equals(orderId))
                .orElseThrow(() -> new NotFoundException("邮件记录不存在"));
        if (email.getStatus() == OrderEmailStatus.PENDING) {
            throw new BusinessException("这封邮件正在排队发送");
        }
        email.requeue(Instant.now());
    }
}
