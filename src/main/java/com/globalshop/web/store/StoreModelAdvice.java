package com.globalshop.web.store;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import com.globalshop.cart.Cart;
import com.globalshop.catalog.CatalogService;
import com.globalshop.catalog.Category;
import com.globalshop.config.ShopProperties;
import com.globalshop.user.ShopUserPrincipal;

/** Values every storefront page needs (header, cart badge, currency). */
@ControllerAdvice(basePackages = "com.globalshop.web.store")
public class StoreModelAdvice {

    private final ShopProperties props;
    private final CatalogService catalog;
    private final Cart cart;

    public StoreModelAdvice(ShopProperties props, CatalogService catalog, Cart cart) {
        this.props = props;
        this.catalog = catalog;
        this.cart = cart;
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

    @ModelAttribute("cartCount")
    public int cartCount() {
        return cart.getTotalQuantity();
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
