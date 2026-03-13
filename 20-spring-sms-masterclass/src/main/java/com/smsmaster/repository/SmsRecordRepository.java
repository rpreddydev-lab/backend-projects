package com.smsmaster.repository;

import com.smsmaster.domain.SmsRecord;
import com.smsmaster.domain.SmsProvider;
import com.smsmaster.domain.SmsStatus;
import com.smsmaster.domain.SmsType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface SmsRecordRepository extends JpaRepository<SmsRecord, String> {

    Page<SmsRecord> findByStatus(SmsStatus status, Pageable pageable);

    Page<SmsRecord> findBySmsType(SmsType type, Pageable pageable);

    Page<SmsRecord> findByToNumber(String toNumber, Pageable pageable);

    Optional<SmsRecord> findByCorrelationId(String correlationId);

    /** All FAILED records still eligible for retry. */
    @Query("SELECT r FROM SmsRecord r WHERE r.status = 'FAILED' AND r.attempts < r.maxAttempts")
    List<SmsRecord> findRetryable();

    /** FAILED records older than the threshold (dead-letter candidates). */
    @Query("SELECT r FROM SmsRecord r WHERE r.status = 'FAILED' AND r.createdAt < :threshold")
    List<SmsRecord> findStaleFailed(@Param("threshold") Instant threshold);

    @Query("SELECT COUNT(r) FROM SmsRecord r WHERE r.status = :status")
    long countByStatus(@Param("status") SmsStatus status);

    @Query("SELECT COUNT(r) FROM SmsRecord r WHERE r.createdAt >= :since")
    long countSince(@Param("since") Instant since);

    @Query("SELECT r.status, COUNT(r) FROM SmsRecord r GROUP BY r.status")
    List<Object[]> countGroupedByStatus();

    @Query("SELECT r.provider, COUNT(r) FROM SmsRecord r GROUP BY r.provider")
    List<Object[]> countGroupedByProvider();

    @Modifying
    @Query("UPDATE SmsRecord r SET r.status = :status, r.updatedAt = :now WHERE r.id = :id")
    void updateStatus(@Param("id") String id,
                      @Param("status") SmsStatus status,
                      @Param("now") Instant now);

    /** Find OTP record for a given phone number, not yet expired and still pending. */
    @Query("""
        SELECT r FROM SmsRecord r
        WHERE r.toNumber = :toNumber
          AND r.smsType = 'OTP'
          AND r.status  = 'SENT'
          AND r.otpExpiresAt > :now
        ORDER BY r.createdAt DESC
        """)
    List<SmsRecord> findActiveOtp(@Param("toNumber") String toNumber,
                                  @Param("now") Instant now);
}
