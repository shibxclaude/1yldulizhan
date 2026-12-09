package com.globalshop.web.payment;

import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import com.globalshop.common.BusinessException;
import com.globalshop.common.Money;
import com.globalshop.payment.Payment;
import com.globalshop.payment.PaymentService;
import com.globalshop.payment.PaymentStatus;

/** Fake hosted checkout page for local development (provider=mock). */
@Controller
@RequestMapping("/payment/mock")
@ConditionalOnProperty(name = "shop.payment.provider", havingValue = "mock", matchIfMissing = true)
public class MockPaymentController {

    private final PaymentService paymentService;

    public MockPaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @GetMapping("/{sessionId}")
    public String page(@PathVariable String sessionId, Model model) {
        Payment payment = paymentService.findBySession(sessionId);
        model.addAttribute("payment", payment);
        model.addAttribute("order", payment.getOrder());
        return "payment/mock";
    }

    @PostMapping("/{sessionId}/pay")
    public String pay(@PathVariable String sessionId) {
        Payment payment = paymentService.findBySession(sessionId);
        if (payment.getStatus() != PaymentStatus.CREATED) {
            throw new BusinessException("This checkout session is no longer open.");
        }
        paymentService.handlePaymentSucceeded(sessionId, "mock_pi_" + UUID.randomUUID().toString().substring(0, 12),
                Money.toMinorUnits(payment.getAmount(), payment.getCurrency()), payment.getCurrency());
        return "redirect:" + paymentService.orderUrl(payment.getOrder()) + "&paid=1";
    }

    @PostMapping("/{sessionId}/cancel")
    public String cancel(@PathVariable String sessionId) {
        Payment payment = paymentService.findBySession(sessionId);
        return "redirect:" + paymentService.orderUrl(payment.getOrder());
    }
}
