package com.globalshop.web.store;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.globalshop.common.BusinessException;
import com.globalshop.order.OrderService;
import com.globalshop.order.OrderStatus;
import com.globalshop.order.ShopOrder;
import com.globalshop.payment.PaymentService;

/** Order status / pay / cancel pages reachable by guests through the secret token link. */
@Controller
@RequestMapping("/orders/{orderNo}")
public class OrderPublicController {

    private final OrderService orderService;
    private final PaymentService paymentService;

    public OrderPublicController(OrderService orderService, PaymentService paymentService) {
        this.orderService = orderService;
        this.paymentService = paymentService;
    }

    @GetMapping
    public String view(@PathVariable String orderNo, @RequestParam String token,
                       @RequestParam(required = false) String paid, Model model) {
        ShopOrder order = orderService.findForCustomer(orderNo, token);
        model.addAttribute("order", order);
        model.addAttribute("token", token);
        model.addAttribute("canPay", order.getStatus() == OrderStatus.PENDING_PAYMENT);
        // The shopper came back from the provider but the webhook hasn't landed yet.
        model.addAttribute("processing", paid != null && order.getStatus() == OrderStatus.PENDING_PAYMENT);
        return "store/order";
    }

    @PostMapping("/pay")
    public String pay(@PathVariable String orderNo, @RequestParam String token, RedirectAttributes ra) {
        try {
            return "redirect:" + paymentService.startCheckout(orderNo, token);
        } catch (BusinessException e) {
            ra.addFlashAttribute("error", e.getMessage());
            ra.addAttribute("token", token);
            return "redirect:/orders/" + orderNo;
        }
    }

    @PostMapping("/cancel")
    public String cancel(@PathVariable String orderNo, @RequestParam String token, RedirectAttributes ra) {
        try {
            orderService.cancelByCustomer(orderNo, token);
            ra.addFlashAttribute("message", "Your order has been cancelled.");
        } catch (BusinessException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        ra.addAttribute("token", token);
        return "redirect:/orders/" + orderNo;
    }
}
