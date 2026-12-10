package com.globalshop.notify;

import java.time.Instant;

import com.globalshop.common.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

@Entity
@Table(name = "order_emails")
public class OrderEmail extends BaseEntity {

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private OrderEmailKind kind;

    @Column(nullable = false)
    private String recipient;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderEmailStatus status = OrderEmailStatus.PENDING;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt;

    @Column(name = "last_error", length = 1000)
    private String lastError;

    @Column(name = "sent_at")
    private Instant sentAt;

    protected OrderEmail() {
    }

    public Long getOrderId() {
        return orderId;
    }

    public OrderEmailKind getKind() {
        return kind;
    }

    public String getRecipient() {
        return recipient;
    }

    public OrderEmailStatus getStatus() {
        return status;
    }

    public int getAttempts() {
        return attempts;
    }

    public Instant getNextAttemptAt() {
        return nextAttemptAt;
    }

    public String getLastError() {
        return lastError;
    }

    public Instant getSentAt() {
        return sentAt;
    }

    void markSent(Instant now) {
        status = OrderEmailStatus.SENT;
        attempts++;
        sentAt = now;
        lastError = null;
    }

    void markSkipped() {
        status = OrderEmailStatus.SKIPPED;
        lastError = "MAIL_HOST 未配置，邮件内容只写入了应用日志";
    }

    /** Records a failed attempt; retries later, or gives up after the last delay. */
    void markFailedAttempt(String error, Instant now) {
        attempts++;
        lastError = error == null ? null : error.length() > 1000 ? error.substring(0, 1000) : error;
        var delay = OrderEmailJob.retryDelay(attempts);
        if (delay == null) {
            status = OrderEmailStatus.FAILED;
        } else {
            nextAttemptAt = now.plus(delay);
        }
    }

    void requeue(Instant now) {
        status = OrderEmailStatus.PENDING;
        attempts = 0;
        nextAttemptAt = now;
        lastError = null;
    }
}
