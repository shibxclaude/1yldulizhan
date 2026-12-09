package com.globalshop.web.store;

import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.globalshop.cart.Cart;
import com.globalshop.cart.CartService;
import com.globalshop.cart.CartView;
import com.globalshop.common.BusinessException;
import com.globalshop.common.Countries;
import com.globalshop.order.CheckoutForm;
import com.globalshop.order.OrderService;
import com.globalshop.order.ShopOrder;
import com.globalshop.payment.PaymentService;
import com.globalshop.user.ShopUserPrincipal;

import jakarta.validation.Valid;

@Controller
public class CheckoutController {

    private final Cart cart;
    private final CartService cartService;
    private final OrderService orderService;
    private final PaymentService paymentService;
    private final CheckoutTokens checkoutTokens;

    public CheckoutController(Cart cart, CartService cartService, OrderService orderService, PaymentService paymentService,
                              CheckoutTokens checkoutTokens) {
        this.checkoutTokens = checkoutTokens;
        this.cart = cart;
        this.cartService = cartService;
        this.orderService = orderService;
        this.paymentService = paymentService;
    }

    @GetMapping("/checkout")
    public String checkout(@AuthenticationPrincipal ShopUserPrincipal user, Model model, RedirectAttributes ra) {
        CartView view = cartService.view(cart);
        if (!view.isCheckoutAllowed()) {
            if (!view.warnings().isEmpty()) {
                ra.addFlashAttribute("error", String.join(" ", view.warnings()));
            }
            return "redirect:/cart";
        }
        CheckoutForm form = new CheckoutForm();
        form.setCheckoutToken(checkoutTokens.issue());
        if (user != null) {
            form.setEmail(user.getUsername());
            form.setFullName(user.getFullName());
        }
        model.addAttribute("form", form);
        return render(view, model);
    }

    @PostMapping("/checkout")
    public String placeOrder(@Valid @ModelAttribute("form") CheckoutForm form, BindingResult binding,
                             @AuthenticationPrincipal ShopUserPrincipal user, Model model, RedirectAttributes ra) {
        if (binding.hasErrors()) {
            return render(cartService.view(cart), model);
        }
        String token = form.getCheckoutToken();
        if (!checkoutTokens.wasIssued(token)) {
            ra.addFlashAttribute("error", "Your checkout page expired. Please review your order and place it again.");
            return "redirect:/checkout";
        }
        // One order per checkout page. A resubmit after the first one finished finds the order here; a resubmit
        // racing the first one waits on the unique checkout_token index inside placeOrder, fails, and lands here
        // too. Either way the shopper is sent to the order that was placed.
        Optional<ShopOrder> already = orderService.findByCheckoutToken(token);
        if (already.isPresent()) {
            cart.clear();
            return startPayment(already.get().getOrderNo(), already.get().getAccessToken(), ra);
        }
        ShopOrder order;
        try {
            order = orderService.placeOrder(cart, form, user == null ? null : user.getId());
        } catch (DataIntegrityViolationException e) {
            ShopOrder first = orderService.findByCheckoutToken(token).orElseThrow(() -> e);
            // This request's copy of the session still holds the cart; empty it so it isn't written back.
            cart.clear();
            return startPayment(first.getOrderNo(), first.getAccessToken(), ra);
        } catch (BusinessException e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/cart";
        }
        cart.clear();
        return startPayment(order.getOrderNo(), order.getAccessToken(), ra);
    }

    /** Sends the shopper to the payment page (an open checkout session is reused), or to the order page. */
    private String startPayment(String orderNo, String accessToken, RedirectAttributes ra) {
        try {
            return "redirect:" + paymentService.startCheckout(orderNo, accessToken);
        } catch (BusinessException e) {
            ra.addFlashAttribute("error", e.getMessage());
            ra.addAttribute("token", accessToken);
            return "redirect:/orders/" + orderNo;
        }
    }

    private String render(CartView view, Model model) {
        model.addAttribute("cart", view);
        model.addAttribute("countries", Countries.all());
        return "store/checkout";
    }
}
