package com.emailmaster.repository;

import com.emailmaster.domain.EmailRecord;
import com.emailmaster.domain.EmailStatus;
import com.emailmaster.domain.EmailType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface EmailRecordRepository extends JpaRepository<EmailRecord, String> {

    Page<EmailRecord> findByRecipient(String recipient, Pageable pageable);

    Page<EmailRecord> findByStatus(EmailStatus status, Pageable pageable);

    Page<EmailRecord> findByEmailType(EmailType type, Pageable pageable);

    Optional<EmailRecord> findByCorrelationId(String correlationId);

    /** All FAILED records that still have attempts remaining — eligible for retry. */
    @Query("SELECT e FROM EmailRecord e WHERE e.status = 'FAILED' AND e.attempts < e.maxAttempts")
    List<EmailRecord> findRetryable();

    /** FAILED records created before a threshold (for dead-letter reporting). */
    @Query("SELECT e FROM EmailRecord e WHERE e.status = 'FAILED' AND e.createdAt < :threshold")
    List<EmailRecord> findStaleFailed(@Param("threshold") Instant threshold);

    @Query("SELECT COUNT(e) FROM EmailRecord e WHERE e.status = :status")
    long countByStatus(@Param("status") EmailStatus status);

    @Query("SELECT COUNT(e) FROM EmailRecord e WHERE e.createdAt >= :since")
    long countSince(@Param("since") Instant since);

    @Query("SELECT e.status, COUNT(e) FROM EmailRecord e GROUP BY e.status")
    List<Object[]> countGroupedByStatus();

    @Modifying
    @Query("UPDATE EmailRecord e SET e.status = :status, e.updatedAt = :now WHERE e.id = :id")
    void updateStatus(@Param("id") String id,
                      @Param("status") EmailStatus status,
                      @Param("now") Instant now);
}
