package com.globalshop.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;

public interface OrderRepository extends JpaRepository<ShopOrder, Long>, JpaSpecificationExecutor<ShopOrder> {

    Optional<ShopOrder> findByOrderNo(String orderNo);

    boolean existsByOrderNo(String orderNo);

    Optional<ShopOrder> findByCheckoutToken(String checkoutToken);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from ShopOrder o where o.id = :id")
    Optional<ShopOrder> findForUpdateById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from ShopOrder o where o.orderNo = :orderNo")
    Optional<ShopOrder> findForUpdateByOrderNo(String orderNo);

    Page<ShopOrder> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    @Query("select o.id from ShopOrder o where o.status = :status and o.expiresAt < :now order by o.expiresAt asc")
    List<Long> findExpiredIds(OrderStatus status, Instant now, Pageable pageable);

    long countByStatus(OrderStatus status);

    long countByCreatedAtGreaterThanEqual(Instant since);

    @Query("select coalesce(sum(o.total), 0) from ShopOrder o where o.paidAt >= :since and o.status in :statuses")
    BigDecimal sumRevenueSince(Instant since, Collection<OrderStatus> statuses);

    @Query("select count(o) from ShopOrder o where o.paidAt >= :since and o.status in :statuses")
    long countPaidSince(Instant since, Collection<OrderStatus> statuses);

    List<ShopOrder> findTop10ByOrderByCreatedAtDesc();
}
