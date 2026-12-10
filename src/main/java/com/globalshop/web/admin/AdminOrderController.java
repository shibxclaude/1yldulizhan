package com.globalshop.web.admin;

import java.math.BigDecimal;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.globalshop.common.BusinessException;
import com.globalshop.notify.OrderEmails;
import com.globalshop.order.OrderService;
import com.globalshop.order.OrderStatus;
import com.globalshop.order.ShopOrder;
import com.globalshop.payment.Payment;
import com.globalshop.payment.PaymentService;
import com.globalshop.payment.PaymentStatus;

@Controller
@RequestMapping("/admin/orders")
public class AdminOrderController {

    private final OrderService orderService;
    private final PaymentService paymentService;
    private final OrderEmails emails;

    public AdminOrderController(OrderService orderService, PaymentService paymentService, OrderEmails emails) {
        this.orderService = orderService;
        this.paymentService = paymentService;
        this.emails = emails;
    }

    @GetMapping
    public String list(@RequestParam(required = false) String q,
                       @RequestParam(required = false) OrderStatus status,
                       @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("page", orderService.adminSearch(q, status,
                PageRequest.of(Math.max(page, 0), 20, Sort.by("createdAt").descending())));
        model.addAttribute("q", q);
        model.addAttribute("status", status);
        model.addAttribute("statuses", OrderStatus.values());
        model.addAttribute("nav", "orders");
        return "admin/orders";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model) {
        ShopOrder order = orderService.get(id);
        model.addAttribute("order", order);
        var payments = paymentService.paymentsOf(id);
        model.addAttribute("payments", payments);
        // Partial refunds already made at the provider; a refund from here returns the rest.
        BigDecimal alreadyRefunded = payments.stream()
                .filter(p -> p.getStatus() == PaymentStatus.SUCCEEDED)
                .map(Payment::getRefundedAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        model.addAttribute("alreadyRefunded", alreadyRefunded);
        model.addAttribute("refundRemaining", order.getTotal().subtract(alreadyRefunded).max(BigDecimal.ZERO));
        model.addAttribute("emails", emails.ofOrder(id));
        model.addAttribute("nav", "orders");
        return "admin/order-detail";
    }

    @PostMapping("/{id}/ship")
    public String ship(@PathVariable Long id, @RequestParam String carrier, @RequestParam String trackingNo,
                       RedirectAttributes ra) {
        return run(id, ra, () -> orderService.ship(id, carrier, trackingNo), "已保存物流信息");
    }

    @PostMapping("/{id}/complete")
    public String complete(@PathVariable Long id, RedirectAttributes ra) {
        return run(id, ra, () -> orderService.complete(id), "订单已完成");
    }

    @PostMapping("/{id}/confirm-payment")
    public String confirmPayment(@PathVariable Long id, RedirectAttributes ra) {
        return run(id, ra, () -> orderService.confirmPayment(id), "已确认收款，订单转为待发货");
    }

    @PostMapping("/{id}/cancel")
    public String cancel(@PathVariable Long id, @RequestParam(required = false) String reason, RedirectAttributes ra) {
        return run(id, ra, () -> orderService.cancelByAdmin(id, reason), "订单已取消，库存已释放");
    }

    @PostMapping("/{id}/refund")
    public String refund(@PathVariable Long id, RedirectAttributes ra) {
        return run(id, ra, () -> paymentService.refundByAdmin(id), "已全额退款");
    }

    @PostMapping("/{id}/emails/{emailId}/resend")
    public String resendEmail(@PathVariable Long id, @PathVariable Long emailId, RedirectAttributes ra) {
        return run(id, ra, () -> emails.resend(id, emailId), "邮件已重新排队，稍后发送");
    }

    @PostMapping("/{id}/note")
    public String note(@PathVariable Long id, @RequestParam(required = false) String adminNote, RedirectAttributes ra) {
        return run(id, ra, () -> orderService.updateAdminNote(id, adminNote), "备注已保存");
    }

    private String run(Long id, RedirectAttributes ra, Runnable action, String ok) {
        try {
            action.run();
            ra.addFlashAttribute("message", ok);
        } catch (BusinessException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/orders/" + id;
    }
}
