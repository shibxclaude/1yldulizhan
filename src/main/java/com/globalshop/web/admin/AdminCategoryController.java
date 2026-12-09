package com.globalshop.web.admin;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.globalshop.catalog.CategoryForm;
import com.globalshop.catalog.ProductAdminService;
import com.globalshop.common.BusinessException;

import jakarta.validation.Valid;

@Controller
@RequestMapping("/admin/categories")
public class AdminCategoryController {

    private final ProductAdminService service;

    public AdminCategoryController(ProductAdminService service) {
        this.service = service;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("categories", service.allCategories());
        if (!model.containsAttribute("form")) {
            model.addAttribute("form", new CategoryForm());
        }
        model.addAttribute("nav", "categories");
        return "admin/categories";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("form") CategoryForm form, BindingResult binding,
                         Model model, RedirectAttributes ra) {
        if (binding.hasErrors()) {
            return list(model);
        }
        service.saveCategory(null, form);
        ra.addFlashAttribute("message", "分类已创建");
        return "redirect:/admin/categories";
    }

    @GetMapping("/{id}")
    public String edit(@PathVariable Long id, Model model) {
        model.addAttribute("category", service.category(id));
        model.addAttribute("form", CategoryForm.from(service.category(id)));
        model.addAttribute("nav", "categories");
        return "admin/category-edit";
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") CategoryForm form,
                         BindingResult binding, Model model, RedirectAttributes ra) {
        if (binding.hasErrors()) {
            model.addAttribute("category", service.category(id));
            model.addAttribute("nav", "categories");
            return "admin/category-edit";
        }
        service.saveCategory(id, form);
        ra.addFlashAttribute("message", "分类已保存");
        return "redirect:/admin/categories";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes ra) {
        try {
            service.deleteCategory(id);
            ra.addFlashAttribute("message", "分类已删除");
        } catch (BusinessException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/categories";
    }
}
