package com.globalshop.order;

/** Published inside the cancelling transaction; listeners act after commit (e.g. expire open payment sessions). */
public record OrderCancelledEvent(Long orderId) {
}
