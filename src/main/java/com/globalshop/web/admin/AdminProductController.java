package com.globalshop.web.admin;

import java.util.List;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.globalshop.catalog.Product;
import com.globalshop.catalog.ProductAdminService;
import com.globalshop.catalog.ProductForm;
import com.globalshop.catalog.ProductStatus;
import com.globalshop.catalog.VariantForm;
import com.globalshop.common.BusinessException;

import jakarta.validation.Valid;

@Controller
@RequestMapping("/admin/products")
public class AdminProductController {

    private final ProductAdminService service;

    public AdminProductController(ProductAdminService service) {
        this.service = service;
    }

    @GetMapping
    public String list(@RequestParam(required = false) String q,
                       @RequestParam(required = false) ProductStatus status,
                       @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("page", service.search(q, status,
                PageRequest.of(Math.max(page, 0), 20, Sort.by("updatedAt").descending())));
        model.addAttribute("q", q);
        model.addAttribute("status", status);
        model.addAttribute("statuses", ProductStatus.values());
        model.addAttribute("nav", "products");
        return "admin/products";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("form", new ProductForm());
        model.addAttribute("variant", new VariantForm());
        return renderNew(model);
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("form") ProductForm form, BindingResult formBinding,
                         @Valid @ModelAttribute("variant") VariantForm variant, BindingResult variantBinding,
                         Model model, RedirectAttributes ra) {
        if (formBinding.hasErrors() || variantBinding.hasErrors()) {
            return renderNew(model);
        }
        try {
            Product p = service.create(form, variant);
            ra.addFlashAttribute("message", "商品已创建，可以继续上传图片、添加 SKU");
            return "redirect:/admin/products/" + p.getId();
        } catch (BusinessException e) {
            model.addAttribute("error", e.getMessage());
            return renderNew(model);
        }
    }

    private String renderNew(Model model) {
        model.addAttribute("categories", service.allCategories());
        model.addAttribute("statuses", ProductStatus.values());
        model.addAttribute("nav", "products");
        return "admin/product-new";
    }

    @GetMapping("/{id}")
    public String edit(@PathVariable Long id, Model model) {
        Product p = service.get(id);
        if (!model.containsAttribute("form")) {
            model.addAttribute("form", ProductForm.from(p));
        }
        return renderEdit(p, model);
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") ProductForm form,
                         BindingResult binding, Model model, RedirectAttributes ra) {
        if (binding.hasErrors()) {
            return renderEdit(service.get(id), model);
        }
        try {
            service.update(id, form);
            ra.addFlashAttribute("message", "已保存");
        } catch (BusinessException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/products/" + id;
    }

    private String renderEdit(Product p, Model model) {
        model.addAttribute("product", p);
        model.addAttribute("categories", service.allCategories());
        model.addAttribute("statuses", ProductStatus.values());
        model.addAttribute("newVariant", new VariantForm());
        model.addAttribute("nav", "products");
        return "admin/product-edit";
    }

    // ---- variants ----

    @PostMapping("/{id}/variants")
    public String addVariant(@PathVariable Long id, @Valid @ModelAttribute VariantForm form, BindingResult binding,
                             RedirectAttributes ra) {
        return variantAction(id, binding, ra, () -> service.addVariant(id, form), "SKU 已添加");
    }

    @PostMapping("/{id}/variants/{variantId}")
    public String updateVariant(@PathVariable Long id, @PathVariable Long variantId,
                                @Valid @ModelAttribute VariantForm form, BindingResult binding, RedirectAttributes ra) {
        return variantAction(id, binding, ra, () -> service.updateVariant(id, variantId, form), "SKU 已保存");
    }

    @PostMapping("/{id}/variants/{variantId}/delete")
    public String deleteVariant(@PathVariable Long id, @PathVariable Long variantId, RedirectAttributes ra) {
        return variantAction(id, null, ra, () -> service.deleteVariant(id, variantId), "SKU 已删除");
    }

    private String variantAction(Long id, BindingResult binding, RedirectAttributes ra, Runnable action, String ok) {
        if (binding != null && binding.hasErrors()) {
            ra.addFlashAttribute("error", "SKU 信息有误：" + binding.getFieldErrors().stream()
                    .map(e -> e.getField() + " " + e.getDefaultMessage()).toList());
            return "redirect:/admin/products/" + id;
        }
        try {
            action.run();
            ra.addFlashAttribute("message", ok);
        } catch (BusinessException e) {
            ra.addFlashAttribute("error", e.getMessage());
        } catch (OptimisticLockingFailureException e) {
            ra.addFlashAttribute("error", "这条数据刚被其他操作修改，请刷新后重试");
        }
        return "redirect:/admin/products/" + id;
    }

    // ---- images ----

    @PostMapping("/{id}/images")
    public String uploadImages(@PathVariable Long id, @RequestParam("files") List<MultipartFile> files,
                               RedirectAttributes ra) {
        return variantAction(id, null, ra, () -> service.addImages(id, files), "图片已上传");
    }

    @PostMapping("/{id}/images/url")
    public String addImageUrl(@PathVariable Long id, @RequestParam String url, RedirectAttributes ra) {
        return variantAction(id, null, ra, () -> service.addImageUrl(id, url), "图片已添加");
    }

    @PostMapping("/{id}/images/{imageId}/cover")
    public String makeCover(@PathVariable Long id, @PathVariable Long imageId, RedirectAttributes ra) {
        return variantAction(id, null, ra, () -> service.makeCover(id, imageId), "已设为封面");
    }

    @PostMapping("/{id}/images/{imageId}/delete")
    public String deleteImage(@PathVariable Long id, @PathVariable Long imageId, RedirectAttributes ra) {
        return variantAction(id, null, ra, () -> service.deleteImage(id, imageId), "图片已删除");
    }
}
