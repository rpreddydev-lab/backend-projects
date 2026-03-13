package com.reportmaster.repository;

import com.reportmaster.domain.ReportJob;
import com.reportmaster.domain.ReportStatus;
import com.reportmaster.domain.ReportType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface ReportJobRepository extends JpaRepository<ReportJob, String> {

    Page<ReportJob> findByStatus(ReportStatus status, Pageable pageable);

    Page<ReportJob> findByRequestedBy(String requestedBy, Pageable pageable);

    Page<ReportJob> findByReportType(ReportType type, Pageable pageable);

    /** Find completed jobs that have passed their expiry time */
    @Query("SELECT r FROM ReportJob r WHERE r.status = 'COMPLETED' AND r.expiresAt < :now")
    List<ReportJob> findExpired(@Param("now") Instant now);

    /** Find jobs stuck in RUNNING state (likely crashed) */
    @Query("SELECT r FROM ReportJob r WHERE r.status = 'RUNNING' AND r.startedAt < :threshold")
    List<ReportJob> findStaleRunning(@Param("threshold") Instant threshold);

    @Modifying
    @Query("UPDATE ReportJob r SET r.status = :status, r.updatedAt = :now WHERE r.id = :id")
    int updateStatus(@Param("id") String id,
                     @Param("status") ReportStatus status,
                     @Param("now") Instant now);

    long countByStatus(ReportStatus status);

    @Query("SELECT r.status, COUNT(r) FROM ReportJob r GROUP BY r.status")
    List<Object[]> countGroupedByStatus();

    @Query("SELECT r.reportType, COUNT(r) FROM ReportJob r GROUP BY r.reportType")
    List<Object[]> countGroupedByType();

    @Query("SELECT r.format, COUNT(r) FROM ReportJob r GROUP BY r.format")
    List<Object[]> countGroupedByFormat();

    @Query("SELECT COUNT(r) FROM ReportJob r WHERE r.createdAt >= :since")
    long countSince(@Param("since") Instant since);

    @Query("SELECT COALESCE(AVG(r.durationMs), 0) FROM ReportJob r WHERE r.status = 'COMPLETED'")
    Double avgDurationMs();
}
