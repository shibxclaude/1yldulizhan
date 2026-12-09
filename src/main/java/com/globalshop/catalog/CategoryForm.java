package com.globalshop.catalog;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class CategoryForm {

    @NotBlank(message = "请填写分类名称")
    @Size(max = 120)
    private String name;

    @Size(max = 140)
    @Pattern(regexp = "^$|^[a-z0-9]+(-[a-z0-9]+)*$", message = "只能包含小写字母、数字和连字符")
    private String slug;

    @Size(max = 1000)
    private String description;

    private int sortOrder;

    private boolean active = true;

    public static CategoryForm from(Category c) {
        CategoryForm f = new CategoryForm();
        f.name = c.getName();
        f.slug = c.getSlug();
        f.description = c.getDescription();
        f.sortOrder = c.getSortOrder();
        f.active = c.isActive();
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

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(int sortOrder) {
        this.sortOrder = sortOrder;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
