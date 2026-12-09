package com.globalshop.web.store;

import java.util.List;

import org.springframework.aop.scope.ScopedProxyUtils;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import com.globalshop.cart.Cart;
import com.globalshop.catalog.CatalogService;
import com.globalshop.catalog.Category;
import com.globalshop.config.ShopProperties;
import com.globalshop.user.ShopUserPrincipal;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/** Values every storefront page needs (header, cart badge, currency). */
@ControllerAdvice(basePackages = "com.globalshop.web.store")
public class StoreModelAdvice {

    private final ShopProperties props;
    private final CatalogService catalog;
    /** Session attribute under which the session-scoped "cart" bean is stored. */
    private static final String CART_ATTRIBUTE = ScopedProxyUtils.getTargetBeanName("cart");

    public StoreModelAdvice(ShopProperties props, CatalogService catalog) {
        this.props = props;
        this.catalog = catalog;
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
