package com.globalshop.order;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Cancels unpaid orders past their payment deadline and releases their stock. Safe to run on several nodes. */
@Component
public class OrderExpiryJob {

    private static final Logger log = LoggerFactory.getLogger(OrderExpiryJob.class);

    private final OrderService orderService;

    public OrderExpiryJob(OrderService orderService) {
        this.orderService = orderService;
    }

    @Scheduled(fixedDelayString = "PT1M", initialDelayString = "PT30S")
    public void run() {
        for (Long id : orderService.expiredOrderIds(200)) {
            try {
                orderService.cancelIfExpired(id);
            } catch (RuntimeException e) {
                log.warn("Failed to expire order {}", id, e);
            }
        }
    }
}
