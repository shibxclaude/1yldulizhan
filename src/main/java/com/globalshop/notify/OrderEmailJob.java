package com.globalshop.notify;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import com.globalshop.config.ShopProperties;
import com.globalshop.order.OrderRepository;
import com.globalshop.order.ShopOrder;

import jakarta.mail.internet.MimeMessage;

/**
 * Delivers queued order emails. Each email is claimed with a row lock (safe on several nodes), sent, and its
 * result recorded in the same transaction. Failures are retried with growing delays, then marked FAILED.
 */
@Component
public class OrderEmailJob {

    private static final Logger log = LoggerFactory.getLogger(OrderEmailJob.class);
    /** Wait before attempt n+1 after n failed attempts; after the last one the email is FAILED. */
    private static final List<Duration> RETRY_DELAYS = List.of(
            Duration.ofMinutes(1), Duration.ofMinutes(5), Duration.ofMinutes(30), Duration.ofHours(2), Duration.ofHours(6));
    private static final int MAX_PER_RUN = 50;

    private final OrderEmailRepository emails;
    private final OrderRepository orders;
    private final OrderEmailComposer composer;
    private final ObjectProvider<JavaMailSender> mailSender;
    private final MailSettings settings;
    private final ShopProperties props;
    private final TransactionTemplate tx;
    private final boolean mailConfigured;

    public OrderEmailJob(OrderEmailRepository emails, OrderRepository orders, OrderEmailComposer composer,
                         ObjectProvider<JavaMailSender> mailSender, MailSettings settings, ShopProperties props,
                         TransactionTemplate tx, @Value("${spring.mail.host:}") String mailHost) {
        this.emails = emails;
        this.orders = orders;
        this.composer = composer;
        this.mailSender = mailSender;
        this.settings = settings;
        this.props = props;
        this.tx = tx;
        this.mailConfigured = StringUtils.hasText(mailHost);
        if (!mailConfigured) {
            log.warn("MAIL_HOST is not set: order emails will be written to the log, not sent");
        }
    }

    static Duration retryDelay(int failedAttempts) {
        return failedAttempts <= RETRY_DELAYS.size() ? RETRY_DELAYS.get(failedAttempts - 1) : null;
    }

    @Scheduled(fixedDelayString = "${shop.mail.poll-interval:PT15S}", initialDelayString = "${shop.mail.poll-initial-delay:PT20S}")
    public void run() {
        for (int i = 0; i < MAX_PER_RUN; i++) {
            Boolean handled = tx.execute(status -> deliverNext());
            if (!Boolean.TRUE.equals(handled)) {
                return;
            }
        }
    }

    /** Sends one due email; returns false when nothing is due. Runs inside a transaction. */
    private boolean deliverNext() {
        Optional<OrderEmail> claimed = emails.claimNextDue();
        if (claimed.isEmpty()) {
            return false;
        }
        OrderEmail email = claimed.get();
        Instant now = Instant.now();
        try {
            ShopOrder order = orders.findById(email.getOrderId()).orElseThrow();
            OrderEmailComposer.Message message = composer.compose(order, email.getKind());
            if (!mailConfigured) {
                log.info("Email not sent (no MAIL_HOST) to {}: {}\n{}", email.getRecipient(), message.subject(), message.text());
                email.markSkipped();
                return true;
            }
            send(email.getRecipient(), message);
            email.markSent(now);
            log.info("Sent {} email for order {}", email.getKind(), order.getOrderNo());
        } catch (Exception e) {
            email.markFailedAttempt(e.getClass().getSimpleName() + ": " + e.getMessage(), now);
            log.warn("Sending {} email #{} failed (attempt {}): {}", email.getKind(), email.getId(), email.getAttempts(),
                    e.getMessage());
        }
        return true;
    }

    private void send(String to, OrderEmailComposer.Message message) throws Exception {
        JavaMailSender sender = mailSender.getObject();
        MimeMessage mime = sender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(mime, true, "UTF-8");
        helper.setFrom(settings.from(), props.name());
        if (settings.replyTo() != null) {
            helper.setReplyTo(settings.replyTo());
        }
        helper.setTo(to);
        helper.setSubject(message.subject());
        helper.setText(message.text(), message.html());
        sender.send(mime);
    }
}
