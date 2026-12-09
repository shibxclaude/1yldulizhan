package com.globalshop.web.store;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.globalshop.cart.Cart;
import com.globalshop.cart.CartService;
import com.globalshop.config.SessionLifetime;
import com.globalshop.common.BusinessException;

import jakarta.servlet.http.HttpServletRequest;

@Controller
@RequestMapping("/cart")
public class CartController {

    private final Cart cart;
    private final CartService cartService;

    public CartController(Cart cart, CartService cartService) {
        this.cart = cart;
        this.cartService = cartService;
    }

    @GetMapping
    public String view(Model model) {
        model.addAttribute("cart", cartService.view(cart));
        return "store/cart";
    }

    @PostMapping("/add")
    public String add(@RequestParam Long variantId,
                      @RequestParam(defaultValue = "1") int quantity,
                      @RequestParam(required = false) String returnTo,
                      HttpServletRequest request, RedirectAttributes ra) {
        try {
            cartService.add(cart, variantId, Math.clamp(quantity, 1, Cart.MAX_QTY_PER_LINE));
            SessionLifetime.keep(request);
            ra.addFlashAttribute("message", "Added to your cart.");
        } catch (BusinessException e) {
            ra.addFlashAttribute("error", e.getMessage());
            if (returnTo != null && returnTo.startsWith("/p/")) {
                return "redirect:" + returnTo;
            }
        }
        return "redirect:/cart";
    }

    @PostMapping("/update")
    public String update(@RequestParam Long variantId, @RequestParam int quantity) {
        cart.update(variantId, quantity);
        return "redirect:/cart";
    }

    @PostMapping("/remove")
    public String remove(@RequestParam Long variantId) {
        cart.remove(variantId);
        return "redirect:/cart";
    }
}
