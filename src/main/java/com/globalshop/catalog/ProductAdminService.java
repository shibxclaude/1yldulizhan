package com.globalshop.catalog;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Locale;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import com.globalshop.common.BusinessException;
import com.globalshop.common.NotFoundException;
import com.globalshop.common.Slugs;

/** Write-side catalog operations for the admin console. */
@Service
@Transactional
public class ProductAdminService {

    private final ProductRepository products;
    private final ProductVariantRepository variants;
    private final CategoryRepository categories;
    private final StorageService storage;

    public ProductAdminService(ProductRepository products, ProductVariantRepository variants,
                               CategoryRepository categories, StorageService storage) {
        this.products = products;
        this.variants = variants;
        this.categories = categories;
        this.storage = storage;
    }

    // ---------------- products ----------------

    @Transactional(readOnly = true)
    public Page<Product> search(String q, ProductStatus status, Pageable pageable) {
        Specification<Product> spec = (root, query, cb) -> cb.conjunction();
        if (StringUtils.hasText(q)) {
            String like = "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
            spec = spec.and((root, query, cb) -> cb.like(cb.lower(root.get("name")), like));
        }
        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        return products.findAll(spec, pageable);
    }

    @Transactional(readOnly = true)
    public Product get(Long id) {
        return products.findById(id).orElseThrow(() -> new NotFoundException("商品不存在"));
    }

    public Product create(ProductForm form, VariantForm firstVariant) {
        Product p = new Product();
        apply(p, form);
        p.addVariant(newVariant(firstVariant));
        return products.save(p);
    }

    public void update(Long id, ProductForm form) {
        Product p = get(id);
        apply(p, form);
        if (p.getStatus() == ProductStatus.ACTIVE && p.getActiveVariants().isEmpty()) {
            throw new BusinessException("上架前至少需要一个启用的 SKU");
        }
    }

    private void apply(Product p, ProductForm f) {
        p.setName(f.getName().trim());
        String slug = StringUtils.hasText(f.getSlug()) ? f.getSlug() : Slugs.slugify(f.getName());
        p.setSlug(uniqueProductSlug(slug, p.getId()));
        p.setCategory(f.getCategoryId() == null ? null
                : categories.findById(f.getCategoryId()).orElseThrow(() -> new BusinessException("分类不存在")));
        p.setSummary(blankToNull(f.getSummary()));
        p.setDescription(blankToNull(f.getDescription()));
        p.setStatus(f.getStatus());
        p.setFeatured(f.isFeatured());
        p.setSeoTitle(blankToNull(f.getSeoTitle()));
        p.setSeoDescription(blankToNull(f.getSeoDescription()));
    }

    private String uniqueProductSlug(String base, Long selfId) {
        String candidate = base;
        int n = 2;
        while (selfId == null ? products.existsBySlug(candidate) : products.existsBySlugAndIdNot(candidate, selfId)) {
            candidate = base + "-" + n++;
        }
        return candidate;
    }

    // ---------------- variants ----------------

    public void addVariant(Long productId, VariantForm form) {
        get(productId).addVariant(newVariant(form));
    }

    public void updateVariant(Long productId, Long variantId, VariantForm form) {
        ProductVariant v = variantOf(productId, variantId);
        String sku = form.getSku().trim();
        if (variants.existsBySkuAndIdNot(sku, variantId)) {
            throw new BusinessException("SKU 已存在: " + sku);
        }
        if (form.getOriginalStock() == null) {
            throw new BusinessException("页面已过期，请刷新后再保存");
        }
        v.setSku(sku);
        copy(form, v);
        Product p = v.getProduct();
        if (p.getStatus() == ProductStatus.ACTIVE && p.getActiveVariants().isEmpty()) {
            throw new BusinessException("已上架商品至少需要一个启用的 SKU");
        }
        // Apply the admin's change as a delta on the live stock: orders placed (or released) while the
        // form was open stay counted instead of being overwritten by the stale number in the form.
        int delta = form.getStock() - form.getOriginalStock();
        if (delta != 0 && variants.adjustStock(variantId, delta) == 0) {
            throw new BusinessException("库存刚有变动，减少 " + (-delta) + " 件后会小于 0，请刷新后重新填写");
        }
    }

    public void deleteVariant(Long productId, Long variantId) {
        Product p = get(productId);
        ProductVariant v = variantOf(productId, variantId);
        if (p.getVariants().size() <= 1) {
            throw new BusinessException("商品至少保留一个 SKU，可以改为停用");
        }
        p.getVariants().remove(v);
    }

    private ProductVariant newVariant(VariantForm form) {
        String sku = form.getSku().trim();
        if (variants.existsBySku(sku)) {
            throw new BusinessException("SKU 已存在: " + sku);
        }
        ProductVariant v = new ProductVariant();
        v.setSku(sku);
        copy(form, v);
        v.setStock(form.getStock());
        return v;
    }

    /** Copies everything except stock, which is set on create and adjusted by delta on update. */
    private static void copy(VariantForm f, ProductVariant v) {
        v.setTitle(StringUtils.hasText(f.getTitle()) ? f.getTitle().trim() : "Default");
        v.setPrice(f.getPrice());
        v.setCompareAtPrice(f.getCompareAtPrice());
        v.setWeightGrams(f.getWeightGrams());
        v.setActive(f.isActive());
        v.setSortOrder(f.getSortOrder());
    }

    private ProductVariant variantOf(Long productId, Long variantId) {
        ProductVariant v = variants.findById(variantId).orElseThrow(() -> new NotFoundException("SKU 不存在"));
        if (!v.getProduct().getId().equals(productId)) {
            throw new NotFoundException("SKU 不存在");
        }
        return v;
    }

    // ---------------- images ----------------

    public void addImages(Long productId, List<MultipartFile> files) {
        Product p = get(productId);
        int order = p.getImages().size();
        for (MultipartFile file : files) {
            if (file.isEmpty()) {
                continue;
            }
            String url = storage.storeImage(file);
            p.addImage(new ProductImage(url, p.getName(), order++));
        }
    }

    public void addImageUrl(Long productId, String url) {
        String trimmed = url == null ? "" : url.trim();
        if (!isHttpsUrl(trimmed)) {
            throw new BusinessException("请输入以 https:// 开头的完整图片地址（不支持 http，否则 https 页面会出现混合内容）");
        }
        if (trimmed.length() > 500) {
            throw new BusinessException("图片地址太长（最多 500 个字符）");
        }
        Product p = get(productId);
        p.addImage(new ProductImage(trimmed, p.getName(), p.getImages().size()));
    }

    static boolean isHttpsUrl(String url) {
        try {
            URI uri = new URI(url);
            return "https".equalsIgnoreCase(uri.getScheme()) && StringUtils.hasText(uri.getHost())
                    && uri.getUserInfo() == null;
        } catch (URISyntaxException e) {
            return false;
        }
    }

    public void deleteImage(Long productId, Long imageId) {
        Product p = get(productId);
        ProductImage img = p.getImages().stream().filter(i -> i.getId().equals(imageId)).findFirst()
                .orElseThrow(() -> new NotFoundException("图片不存在"));
        p.getImages().remove(img);
        storage.deleteAfterCommit(img.getUrl());
    }

    /** Moves an image to the first position (it becomes the cover image). */
    public void makeCover(Long productId, Long imageId) {
        Product p = get(productId);
        int i = 1;
        for (ProductImage img : p.getImages()) {
            img.setSortOrder(img.getId().equals(imageId) ? 0 : i++);
        }
    }

    // ---------------- categories ----------------

    @Transactional(readOnly = true)
    public List<Category> allCategories() {
        return categories.findAllByOrderBySortOrderAscNameAsc();
    }

    @Transactional(readOnly = true)
    public Category category(Long id) {
        return categories.findById(id).orElseThrow(() -> new NotFoundException("分类不存在"));
    }

    public void saveCategory(Long id, CategoryForm f) {
        Category c = id == null ? new Category() : category(id);
        c.setName(f.getName().trim());
        String base = StringUtils.hasText(f.getSlug()) ? f.getSlug() : Slugs.slugify(f.getName());
        String slug = base;
        int n = 2;
        while (id == null ? categories.existsBySlug(slug) : categories.existsBySlugAndIdNot(slug, id)) {
            slug = base + "-" + n++;
        }
        c.setSlug(slug);
        c.setDescription(blankToNull(f.getDescription()));
        c.setSortOrder(f.getSortOrder());
        c.setActive(f.isActive());
        categories.save(c);
    }

    public void deleteCategory(Long id) {
        if (products.existsByCategoryId(id)) {
            throw new BusinessException("该分类下还有商品，不能删除");
        }
        categories.deleteById(id);
    }

    private static String blankToNull(String s) {
        return StringUtils.hasText(s) ? s.trim() : null;
    }
}
