package com.globalshop.notify;

import java.util.Locale;

import org.springframework.stereotype.Component;
import org.thymeleaf.ITemplateEngine;
import org.thymeleaf.context.Context;

import com.globalshop.common.Formats;
import com.globalshop.config.ShopProperties;
import com.globalshop.order.OrderItem;
import com.globalshop.order.ShippingAddress;
import com.globalshop.order.ShopOrder;

/** Builds the subject, plain-text and HTML bodies (templates/mail/order.html) of a customer email. */
@Component
public class OrderEmailComposer {

    public record Message(String subject, String text, String html) {
    }

    private final ITemplateEngine templates;
    private final Formats fmt;
    private final ShopProperties props;

    public OrderEmailComposer(ITemplateEngine templates, Formats fmt, ShopProperties props) {
        this.templates = templates;
        this.fmt = fmt;
        this.props = props;
    }

    public Message compose(ShopOrder order, OrderEmailKind kind) {
        String orderUrl = props.publicUrl() + "/orders/" + order.getOrderNo() + "?token=" + order.getAccessToken();
        String subject = switch (kind) {
            case ORDER_CONFIRMED -> "Order " + order.getOrderNo() + " confirmed";
            case ORDER_SHIPPED -> "Order " + order.getOrderNo() + " has shipped";
        } + " · " + props.name();

        Context ctx = new Context(Locale.ENGLISH);
        ctx.setVariable("order", order);
        ctx.setVariable("kind", kind.name());
        ctx.setVariable("orderUrl", orderUrl);
        ctx.setVariable("shopName", props.name());
        ctx.setVariable("shopUrl", props.publicUrl());
        ctx.setVariable("fmt", fmt);
        String html = templates.process("mail/order", ctx);

        return new Message(subject, text(order, kind, orderUrl), html);
    }

    private String text(ShopOrder o, OrderEmailKind kind, String orderUrl) {
        StringBuilder b = new StringBuilder();
        String name = o.getShippingAddress().getName();
        b.append("Hi ").append(name).append(",\n\n");
        switch (kind) {
            case ORDER_CONFIRMED -> b.append("Thanks for your order. We've received your payment and will let you know when it ships.\n");
            case ORDER_SHIPPED -> b.append("Your order is on its way.\n\n")
                    .append("Carrier: ").append(o.getCarrier()).append('\n')
                    .append("Tracking number: ").append(o.getTrackingNo()).append('\n');
        }
        b.append("\nOrder ").append(o.getOrderNo()).append("\n\n");
        for (OrderItem i : o.getItems()) {
            b.append(i.getQuantity()).append(" × ").append(i.getDisplayName())
                    .append("  ").append(fmt.money(i.getLineTotal(), o.getCurrency())).append('\n');
        }
        b.append("\nSubtotal  ").append(fmt.money(o.getSubtotal(), o.getCurrency())).append('\n')
                .append("Shipping  ").append(fmt.money(o.getShippingFee(), o.getCurrency())).append('\n')
                .append("Total     ").append(fmt.money(o.getTotal(), o.getCurrency())).append("\n\n");
        ShippingAddress a = o.getShippingAddress();
        b.append("Shipping to:\n").append(name).append('\n').append(a.getLine1()).append('\n');
        if (a.getLine2() != null) {
            b.append(a.getLine2()).append('\n');
        }
        b.append(a.getCity());
        if (a.getState() != null) {
            b.append(", ").append(a.getState());
        }
        b.append(' ').append(a.getPostalCode()).append('\n').append(fmt.country(a.getCountry())).append("\n\n");
        b.append("View your order: ").append(orderUrl).append("\n\n— ").append(props.name()).append('\n');
        return b.toString();
    }
}
