package com.globalshop.order;

public enum OrderStatus {
    PENDING_PAYMENT("待支付", "Awaiting payment"),
    PAID("待发货", "Paid"),
    SHIPPED("已发货", "Shipped"),
    COMPLETED("已完成", "Completed"),
    CANCELLED("已取消", "Cancelled"),
    REFUNDED("已退款", "Refunded");

    private final String label;
    private final String enLabel;

    OrderStatus(String label, String enLabel) {
        this.label = label;
        this.enLabel = enLabel;
    }

    public String getLabel() {
        return label;
    }

    public String getEnLabel() {
        return enLabel;
    }

    public boolean isRefundable() {
        return this == PAID || this == SHIPPED || this == COMPLETED;
    }
}
