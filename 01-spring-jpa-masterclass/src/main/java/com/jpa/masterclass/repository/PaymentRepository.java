package com.jpa.masterclass.repository;

import com.jpa.masterclass.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

/**
 * ============================================================
 * LESSON: Polymorphic Repository for Inheritance
 * ============================================================
 *
 * This single repository handles ALL payment subtypes
 * (CreditCardPayment, BankTransferPayment) because they
 * all share the same SINGLE_TABLE.
 *
 * Hibernate uses the discriminator column (payment_type)
 * to instantiate the correct subclass automatically.
 */
public interface PaymentRepository extends JpaRepository<Payment, Long> {

    // Returns mix of CreditCardPayment and BankTransferPayment objects
    @Query("SELECT p FROM Payment p WHERE TYPE(p) = :#{#type}")
    <T extends Payment> List<T> findByType(Class<T> type);

    // Polymorphic query — gets all regardless of subtype
    @Query("SELECT p FROM Payment p WHERE p.amount >= :minAmount")
    List<Payment> findByMinAmount(java.math.BigDecimal minAmount);
}
