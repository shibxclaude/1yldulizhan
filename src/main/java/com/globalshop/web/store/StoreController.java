package com.globalshop.web.store;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import com.globalshop.cart.ShippingCalculator;
import com.globalshop.catalog.CatalogService;
import com.globalshop.catalog.Category;
import com.globalshop.catalog.Product;

@Controller
public class StoreController {

    private final CatalogService catalog;
    private final ShippingCalculator shipping;

    public StoreController(CatalogService catalog, ShippingCalculator shipping) {
        this.catalog = catalog;
        this.shipping = shipping;
    }

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("featured", catalog.featured());
        model.addAttribute("newArrivals", catalog.newArrivals());
        model.addAttribute("freeShippingThreshold", shipping.getFreeThreshold());
        return "store/index";
    }

    @GetMapping("/products")
    public String products(@RequestParam(required = false) String q,
                           @RequestParam(defaultValue = "0") int page,
                           @RequestParam(required = false) String sort,
                           Model model) {
        model.addAttribute("page", catalog.list(q, page, sort));
        model.addAttribute("q", q);
        model.addAttribute("sort", sort);
        model.addAttribute("heading", q == null || q.isBlank() ? "All products" : "Results for \"" + q.trim() + "\"");
        model.addAttribute("baseUrl", "/products");
        return "store/list";
    }

    @GetMapping("/c/{slug}")
    public String category(@PathVariable String slug,
                           @RequestParam(defaultValue = "0") int page,
                           @RequestParam(required = false) String sort,
                           Model model) {
        Category category = catalog.category(slug);
        model.addAttribute("category", category);
        model.addAttribute("page", catalog.byCategory(category, page, sort));
        model.addAttribute("sort", sort);
        model.addAttribute("heading", category.getName());
        model.addAttribute("baseUrl", "/c/" + category.getSlug());
        return "store/list";
    }

    @GetMapping("/p/{slug}")
    public String product(@PathVariable String slug, Model model) {
        Product product = catalog.product(slug);
        model.addAttribute("product", product);
        return "store/product";
    }
}
