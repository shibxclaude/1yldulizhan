package com.globalshop.catalog;

import java.util.List;
import java.util.Locale;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.globalshop.common.NotFoundException;

/** Read-only catalog queries for the storefront. */
@Service
@Transactional(readOnly = true)
public class CatalogService {

    public static final int PAGE_SIZE = 24;

    private final ProductRepository products;
    private final CategoryRepository categories;

    public CatalogService(ProductRepository products, CategoryRepository categories) {
        this.products = products;
        this.categories = categories;
    }

    public List<Category> activeCategories() {
        return categories.findByActiveTrueOrderBySortOrderAscNameAsc();
    }

    public List<Product> featured() {
        List<Product> featured = products.findTop8ByStatusAndFeaturedTrueOrderByUpdatedAtDesc(ProductStatus.ACTIVE);
        return featured.isEmpty() ? products.findTop8ByStatusOrderByCreatedAtDesc(ProductStatus.ACTIVE) : featured;
    }

    public List<Product> newArrivals() {
        return products.findTop8ByStatusOrderByCreatedAtDesc(ProductStatus.ACTIVE);
    }

    public Page<Product> list(String q, int page, String sort) {
        PageRequest pr = PageRequest.of(Math.max(page, 0), PAGE_SIZE, sortOf(sort));
        if (StringUtils.hasText(q)) {
            String pattern = "%" + q.trim().toLowerCase(Locale.ROOT).replace("%", "").replace("_", "") + "%";
            return products.search(ProductStatus.ACTIVE, pattern, pr);
        }
        return products.findByStatus(ProductStatus.ACTIVE, pr);
    }

    public Category category(String slug) {
        return categories.findBySlugAndActiveTrue(slug).orElseThrow(() -> new NotFoundException("Category not found"));
    }

    public Page<Product> byCategory(Category category, int page, String sort) {
        return products.findByStatusAndCategory(ProductStatus.ACTIVE, category,
                PageRequest.of(Math.max(page, 0), PAGE_SIZE, sortOf(sort)));
    }

    public Product product(String slug) {
        return products.findBySlugAndStatus(slug, ProductStatus.ACTIVE)
                .orElseThrow(() -> new NotFoundException("Product not found"));
    }

    private static Sort sortOf(String sort) {
        // Price lives on variants; sorting by name/date keeps queries simple and index-friendly.
        return switch (sort == null ? "" : sort) {
            case "name" -> Sort.by("name").ascending();
            case "oldest" -> Sort.by("createdAt").ascending();
            default -> Sort.by("createdAt").descending();
        };
    }
}
