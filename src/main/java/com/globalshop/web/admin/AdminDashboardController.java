package com.globalshop.web.admin;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.globalshop.catalog.ProductVariantRepository;
import com.globalshop.order.OrderService;

@Controller
public class AdminDashboardController {

    private final OrderService orderService;
    private final ProductVariantRepository variants;

    public AdminDashboardController(OrderService orderService, ProductVariantRepository variants) {
        this.orderService = orderService;
        this.variants = variants;
    }

    @GetMapping({"/admin", "/admin/"})
    public String dashboard(Model model) {
        model.addAttribute("stats", orderService.dashboard());
        model.addAttribute("lowStock", variants.findLowStock(5, PageRequest.of(0, 10)));
        model.addAttribute("nav", "dashboard");
        return "admin/dashboard";
    }
}
