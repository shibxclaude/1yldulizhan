package com.globalshop.web.store;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.globalshop.order.OrderService;
import com.globalshop.order.ShopOrder;
import com.globalshop.user.RegisterForm;
import com.globalshop.user.ShopUserPrincipal;
import com.globalshop.user.UserService;

import jakarta.validation.Valid;

@Controller
public class AccountController {

    private final UserService userService;
    private final OrderService orderService;

    public AccountController(UserService userService, OrderService orderService) {
        this.userService = userService;
        this.orderService = orderService;
    }

    @GetMapping("/login")
    public String login(@AuthenticationPrincipal ShopUserPrincipal user) {
        return user != null ? "redirect:/" : "store/login";
    }

    @GetMapping("/register")
    public String registerForm(Model model) {
        model.addAttribute("form", new RegisterForm());
        return "store/register";
    }

    @PostMapping("/register")
    public String register(@Valid @ModelAttribute("form") RegisterForm form, BindingResult binding,
                           RedirectAttributes ra) {
        if (binding.hasErrors()) {
            return "store/register";
        }
        try {
            userService.register(form);
        } catch (DataIntegrityViolationException e) {
            // Same email registered concurrently: answer exactly like any other existing email.
        }
        // Identical response whether or not the email already had an account (no account enumeration).
        ra.addFlashAttribute("message",
                "Thanks. If this email wasn't registered before, your account is ready. Sign in below.");
        return "redirect:/login";
    }

    @GetMapping("/account/orders")
    public String orders(@AuthenticationPrincipal ShopUserPrincipal user,
                         @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("page", orderService.ordersOfUser(user.getId(), page));
        return "store/account-orders";
    }

    @GetMapping("/account/orders/{orderNo}")
    public String order(@AuthenticationPrincipal ShopUserPrincipal user, @PathVariable String orderNo,
                        RedirectAttributes ra) {
        ShopOrder order = orderService.findForUser(orderNo, user.getId());
        ra.addAttribute("token", order.getAccessToken());
        return "redirect:/orders/" + order.getOrderNo();
    }
}
