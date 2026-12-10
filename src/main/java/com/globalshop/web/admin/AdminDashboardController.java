package com.globalshop.web.admin;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.globalshop.catalog.ProductVariantRepository;
import com.globalshop.notify.OrderEmails;
import com.globalshop.order.OrderService;

@Controller
public class AdminDashboardController {

    private final OrderService orderService;
    private final ProductVariantRepository variants;
    private final OrderEmails emails;

    public AdminDashboardController(OrderService orderService, ProductVariantRepository variants, OrderEmails emails) {
        this.orderService = orderService;
        this.variants = variants;
        this.emails = emails;
    }

    @GetMapping({"/admin", "/admin/"})
    public String dashboard(Model model) {
        model.addAttribute("stats", orderService.dashboard());
        model.addAttribute("failedEmails", emails.failedOrders(5));
        model.addAttribute("lowStock", variants.findLowStock(5, PageRequest.of(0, 10)));
        model.addAttribute("nav", "dashboard");
        return "admin/dashboard";
    }
}
