package com.paymentgateway.repository;

import com.paymentgateway.domain.Payment;
import com.paymentgateway.domain.PaymentProvider;
import com.paymentgateway.domain.PaymentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, String> {

    Optional<Payment> findByIdempotencyKey(String idempotencyKey);

    Optional<Payment> findByProviderPaymentId(String providerPaymentId);

    Page<Payment> findByStatus(PaymentStatus status, Pageable pageable);

    Page<Payment> findByCustomerEmail(String customerEmail, Pageable pageable);

    Page<Payment> findByOrderId(String orderId, Pageable pageable);

    /** Find payments eligible for retry */
    @Query("""
        SELECT p FROM Payment p
        WHERE p.status = 'FAILED'
          AND p.attempts < p.maxAttempts
        ORDER BY p.updatedAt ASC
        """)
    List<Payment> findRetryablePayments();

    /** Find payments stuck in PROCESSING longer than threshold */
    @Query("""
        SELECT p FROM Payment p
        WHERE p.status = 'PROCESSING'
          AND p.updatedAt < :threshold
        """)
    List<Payment> findStaleProcessingPayments(@Param("threshold") Instant threshold);

    /** Find payments that have exceeded maxAttempts and are still FAILED */
    @Query("""
        SELECT p FROM Payment p
        WHERE p.status = 'FAILED'
          AND p.attempts >= p.maxAttempts
        """)
    List<Payment> findExhaustedPayments();

    /** Find PENDING payments older than threshold (expired) */
    @Query("""
        SELECT p FROM Payment p
        WHERE p.status IN ('INITIATED', 'PENDING')
          AND p.createdAt < :threshold
        """)
    List<Payment> findExpiredPayments(@Param("threshold") Instant threshold);

    @Modifying
    @Query("UPDATE Payment p SET p.status = :status, p.updatedAt = :now WHERE p.id = :id")
    int updateStatus(@Param("id") String id,
                     @Param("status") PaymentStatus status,
                     @Param("now") Instant now);

    long countByStatus(PaymentStatus status);

    @Query("SELECT p.status, COUNT(p) FROM Payment p GROUP BY p.status")
    List<Object[]> countGroupedByStatus();

    @Query("SELECT p.provider, COUNT(p) FROM Payment p GROUP BY p.provider")
    List<Object[]> countGroupedByProvider();

    @Query("SELECT COALESCE(SUM(p.amount), 0) FROM Payment p WHERE p.status = :status")
    java.math.BigDecimal sumAmountByStatus(@Param("status") PaymentStatus status);

    @Query("SELECT COUNT(p) FROM Payment p WHERE p.createdAt >= :since")
    long countSince(@Param("since") Instant since);
}
