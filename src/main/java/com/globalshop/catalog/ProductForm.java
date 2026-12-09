package com.globalshop.catalog;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class ProductForm {

    @NotBlank(message = "请填写商品名称")
    @Size(max = 200)
    private String name;

    @Size(max = 200)
    @Pattern(regexp = "^$|^[a-z0-9]+(-[a-z0-9]+)*$", message = "只能包含小写字母、数字和连字符")
    private String slug;

    private Long categoryId;

    @Size(max = 500)
    private String summary;

    @Size(max = 20000)
    private String description;

    @NotNull
    private ProductStatus status = ProductStatus.DRAFT;

    private boolean featured;

    @Size(max = 200)
    private String seoTitle;

    @Size(max = 500)
    private String seoDescription;

    public static ProductForm from(Product p) {
        ProductForm f = new ProductForm();
        f.name = p.getName();
        f.slug = p.getSlug();
        f.categoryId = p.getCategory() == null ? null : p.getCategory().getId();
        f.summary = p.getSummary();
        f.description = p.getDescription();
        f.status = p.getStatus();
        f.featured = p.isFeatured();
        f.seoTitle = p.getSeoTitle();
        f.seoDescription = p.getSeoDescription();
        return f;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getSlug() {
        return slug;
    }

    public void setSlug(String slug) {
        this.slug = slug;
    }

    public Long getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(Long categoryId) {
        this.categoryId = categoryId;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public ProductStatus getStatus() {
        return status;
    }

    public void setStatus(ProductStatus status) {
        this.status = status;
    }

    public boolean isFeatured() {
        return featured;
    }

    public void setFeatured(boolean featured) {
        this.featured = featured;
    }

    public String getSeoTitle() {
        return seoTitle;
    }

    public void setSeoTitle(String seoTitle) {
        this.seoTitle = seoTitle;
    }

    public String getSeoDescription() {
        return seoDescription;
    }

    public void setSeoDescription(String seoDescription) {
        this.seoDescription = seoDescription;
    }
}
