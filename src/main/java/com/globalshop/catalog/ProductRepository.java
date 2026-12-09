package com.globalshop.catalog;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

    Optional<Product> findBySlugAndStatus(String slug, ProductStatus status);

    Page<Product> findByStatus(ProductStatus status, Pageable pageable);

    Page<Product> findByStatusAndCategory(ProductStatus status, Category category, Pageable pageable);

    List<Product> findTop8ByStatusAndFeaturedTrueOrderByUpdatedAtDesc(ProductStatus status);

    List<Product> findTop8ByStatusOrderByCreatedAtDesc(ProductStatus status);

    @Query("""
            select p from Product p
            where p.status = :status
              and (lower(p.name) like :pattern or lower(p.summary) like :pattern)
            """)
    Page<Product> search(ProductStatus status, String pattern, Pageable pageable);

    boolean existsBySlug(String slug);

    boolean existsBySlugAndIdNot(String slug, Long id);

    boolean existsByCategoryId(Long categoryId);
}
