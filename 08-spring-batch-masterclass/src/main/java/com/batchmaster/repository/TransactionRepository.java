package com.batchmaster.repository;

import com.batchmaster.domain.Transaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    Optional<Transaction> findByReferenceNumber(String referenceNumber);

    boolean existsByReferenceNumber(String referenceNumber);

    List<Transaction> findByStatus(String status);

    Page<Transaction> findByStatus(String status, Pageable pageable);

    List<Transaction> findByCustomerId(Long customerId);

    Page<Transaction> findByCustomerId(Long customerId, Pageable pageable);

    List<Transaction> findByTransactionDateBetween(LocalDate from, LocalDate to);

    Page<Transaction> findByTransactionDateBetween(LocalDate from, LocalDate to, Pageable pageable);

    List<Transaction> findByChannel(String channel);

    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM Transaction t WHERE t.transactionDate BETWEEN :from AND :to")
    BigDecimal sumAmountBetweenDates(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("SELECT COUNT(t) FROM Transaction t WHERE t.transactionDate = :date")
    long countByTransactionDate(@Param("date") LocalDate date);

    @Query("SELECT MIN(t.id) FROM Transaction t")
    Optional<Long> findMinId();

    @Query("SELECT MAX(t.id) FROM Transaction t")
    Optional<Long> findMaxId();
}
