package com.globalshop.notify;

public enum OrderEmailStatus {
    PENDING("待发送"),
    SENT("已发送"),
    /** Gave up after the last retry; an admin can resend. */
    FAILED("发送失败"),
    /** No mail server configured (MAIL_HOST): the email was only written to the log. */
    SKIPPED("未发送（未配置邮件服务）");

    private final String label;

    OrderEmailStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
