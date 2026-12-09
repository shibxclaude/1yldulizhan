package com.globalshop.web.admin;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import com.globalshop.config.ShopProperties;
import com.globalshop.user.ShopUserPrincipal;

@ControllerAdvice(basePackages = "com.globalshop.web.admin")
public class AdminModelAdvice {

    private final ShopProperties props;

    public AdminModelAdvice(ShopProperties props) {
        this.props = props;
    }

    @ModelAttribute("shopName")
    public String shopName() {
        return props.name();
    }

    @ModelAttribute("currency")
    public String currency() {
        return props.currency();
    }

    /** Time zone of every date shown in the admin console (SHOP_TIMEZONE). */
    @ModelAttribute("shopZone")
    public String shopZone() {
        return props.timezone();
    }

    @ModelAttribute("paymentProvider")
    public String paymentProvider() {
        return props.payment().provider();
    }

    @ModelAttribute("currentUser")
    public ShopUserPrincipal currentUser(@AuthenticationPrincipal ShopUserPrincipal user) {
        return user;
    }
}
