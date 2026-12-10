package com.globalshop.web.store;

import java.util.List;

import org.springframework.aop.scope.ScopedProxyUtils;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import com.globalshop.cart.Cart;
import com.globalshop.catalog.CatalogService;
import com.globalshop.catalog.Category;
import com.globalshop.config.PolicySettings;
import com.globalshop.config.ShopProperties;
import com.globalshop.notify.MailSettings;
import com.globalshop.user.ShopUserPrincipal;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/** Values every storefront page needs (header, cart badge, currency). */
@ControllerAdvice(basePackages = "com.globalshop.web.store")
public class StoreModelAdvice {

    private final ShopProperties props;
    private final CatalogService catalog;
    private final PolicySettings policies;
    private final MailSettings mail;
    /** Session attribute under which the session-scoped "cart" bean is stored. */
    private static final String CART_ATTRIBUTE = ScopedProxyUtils.getTargetBeanName("cart");

    public StoreModelAdvice(ShopProperties props, CatalogService catalog, PolicySettings policies, MailSettings mail) {
        this.props = props;
        this.catalog = catalog;
        this.policies = policies;
        this.mail = mail;
    }

    @ModelAttribute("returnWindowDays")
    public int returnWindowDays() {
        return policies.returnWindowDays();
    }

    /** Customer contact address for returns, cancellations and privacy requests; null if none is configured. */
    @ModelAttribute("supportEmail")
    public String supportEmail() {
        return policies.supportEmail() != null ? policies.supportEmail() : mail.replyTo();
    }

    /** The informational cookie notice shows until the visitor dismisses it (see {@link PolicyController}). */
    @ModelAttribute("showCookieNotice")
    public boolean showCookieNotice(HttpServletRequest request) {
        return !PolicyController.noticeDismissed(request);
    }

    /** Path and query of this page, so dismissing the cookie notice without JavaScript comes back here. */
    @ModelAttribute("requestPath")
    public String requestPath(HttpServletRequest request) {
        String query = request.getQueryString();
        return request.getRequestURI() + (query == null ? "" : "?" + query);
    }

    @ModelAttribute("shopName")
    public String shopName() {
        return props.name();
    }

    @ModelAttribute("currency")
    public String currency() {
        return props.currency();
    }

    @ModelAttribute("navCategories")
    public List<Category> navCategories() {
        return catalog.activeCategories();
    }

    /**
     * Reads the cart only if the visitor already has a session. Touching the session-scoped Cart proxy would
     * create a session (and, with JDBC sessions, a database row) for every crawler and one-page visitor.
     */
    @ModelAttribute("cartCount")
    public int cartCount(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object stored = session == null ? null : session.getAttribute(CART_ATTRIBUTE);
        return stored instanceof Cart c ? c.getTotalQuantity() : 0;
    }

    @ModelAttribute("currentUser")
    public ShopUserPrincipal currentUser(@AuthenticationPrincipal ShopUserPrincipal user) {
        return user;
    }

    @ModelAttribute("isAdmin")
    public boolean isAdmin(@AuthenticationPrincipal ShopUserPrincipal user) {
        return user != null && user.isAdmin();
    }
}
