package com.globalshop.catalog;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ProductVariantRepository extends JpaRepository<ProductVariant, Long> {

    @Query("select v from ProductVariant v join fetch v.product where v.id in :ids")
    List<ProductVariant> findWithProductByIdIn(Collection<Long> ids);

    /**
     * Atomically reserves stock. Returns 0 when there isn't enough stock (or the SKU is inactive),
     * so concurrent checkouts can never oversell.
     */
    @Modifying(flushAutomatically = true)
    @Query("""
            update ProductVariant v
               set v.stock = v.stock - :qty, v.version = v.version + 1
             where v.id = :id and v.active = true and v.stock >= :qty
            """)
    int decreaseStock(Long id, int qty);

    @Modifying(flushAutomatically = true)
    @Query("update ProductVariant v set v.stock = v.stock + :qty, v.version = v.version + 1 where v.id = :id")
    int increaseStock(Long id, int qty);

    /** Admin stock correction by a delta; returns 0 if it would make stock negative. */
    @Modifying(flushAutomatically = true)
    @Query("""
            update ProductVariant v
               set v.stock = v.stock + :delta, v.version = v.version + 1
             where v.id = :id and v.stock + :delta >= 0
            """)
    int adjustStock(Long id, int delta);

    @Query("""
            select v from ProductVariant v join fetch v.product p
             where v.active = true and p.status = com.globalshop.catalog.ProductStatus.ACTIVE and v.stock <= :threshold
             order by v.stock asc
            """)
    List<ProductVariant> findLowStock(int threshold, org.springframework.data.domain.Pageable pageable);

    boolean existsBySku(String sku);

    boolean existsBySkuAndIdNot(String sku, Long id);
}
