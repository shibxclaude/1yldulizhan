package com.globalshop.catalog;

public enum ProductStatus {
    DRAFT("草稿"),
    ACTIVE("已上架"),
    ARCHIVED("已下架");

    private final String label;

    ProductStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
