package com.globalshop.notify;

public enum OrderEmailKind {
    /** Payment received: the order is confirmed. */
    ORDER_CONFIRMED("订单确认"),
    /** Handed to the carrier, with tracking details. */
    ORDER_SHIPPED("发货通知");

    private final String label;

    OrderEmailKind(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
