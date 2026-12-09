package com.globalshop.payment;

public enum PaymentStatus {
    CREATED("待支付"),
    SUCCEEDED("支付成功"),
    FAILED("支付失败"),
    EXPIRED("已过期"),
    REFUNDED("已退款");

    private final String label;

    PaymentStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
