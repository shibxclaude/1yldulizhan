package com.globalshop.notify;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderEmailRepository extends JpaRepository<OrderEmail, Long> {

    /** Adds the email unless this order already has one of this kind (never throws on repeats). */
    @Modifying(flushAutomatically = true)
    @Query(value = """
            insert into order_emails (order_id, kind, recipient)
            values (:orderId, :kind, :recipient)
            on conflict (order_id, kind) do nothing""", nativeQuery = true)
    int enqueue(@Param("orderId") Long orderId, @Param("kind") String kind, @Param("recipient") String recipient);

    /**
     * Locks the next due email. SKIP LOCKED lets several nodes run the job: each email is claimed by one of
     * them, and the lock is held until that node has sent it and recorded the result.
     */
    @Query(value = """
            select * from order_emails
            where status = 'PENDING' and next_attempt_at <= now()
            order by next_attempt_at, id
            limit 1
            for update skip locked""", nativeQuery = true)
    Optional<OrderEmail> claimNextDue();

    List<OrderEmail> findByOrderIdOrderByIdAsc(Long orderId);

    long countByStatus(OrderEmailStatus status);

    /** Orders with an email that gave up, most recent first (for the dashboard warning). */
    @Query(value = """
            select o.id as id, o.order_no as orderNo from order_emails e join orders o on o.id = e.order_id
            where e.status = 'FAILED' group by o.id, o.order_no order by max(e.updated_at) desc limit :limit""",
            nativeQuery = true)
    List<FailedOrder> findOrdersWithFailedEmails(@Param("limit") int limit);

    interface FailedOrder {
        Long getId();

        String getOrderNo();
    }
}
