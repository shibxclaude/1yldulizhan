package com.globalshop.payment;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByProviderSessionId(String providerSessionId);

    /** Scalar lookup: does not put a Payment entity into the persistence context before the order is locked. */
    @Query("select p.order.id from Payment p where p.providerSessionId = :sessionId")
    Optional<Long> findOrderIdByProviderSessionId(String sessionId);

    Optional<Payment> findFirstByProviderPaymentId(String providerPaymentId);

    Optional<Payment> findFirstByOrderIdAndStatusOrderByIdDesc(Long orderId, PaymentStatus status);

    List<Payment> findByOrderIdAndStatus(Long orderId, PaymentStatus status);

    List<Payment> findByOrderIdOrderByIdDesc(Long orderId);

    long countByOrderId(Long orderId);
}
