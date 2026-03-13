package com.batchmaster.repository;

import com.batchmaster.domain.BatchJobLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface BatchJobLogRepository extends JpaRepository<BatchJobLog, Long> {

    List<BatchJobLog> findByJobName(String jobName);

    Page<BatchJobLog> findByJobName(String jobName, Pageable pageable);

    List<BatchJobLog> findByStatus(String status);

    Page<BatchJobLog> findByStatus(String status, Pageable pageable);

    Optional<BatchJobLog> findByJobExecutionId(Long jobExecutionId);

    @Query("SELECT b FROM BatchJobLog b WHERE b.jobName = :jobName ORDER BY b.startedAt DESC")
    Page<BatchJobLog> findLatestByJobName(@Param("jobName") String jobName, Pageable pageable);

    @Query("SELECT b FROM BatchJobLog b WHERE b.startedAt BETWEEN :from AND :to ORDER BY b.startedAt DESC")
    List<BatchJobLog> findByStartedAtBetween(@Param("from") Instant from, @Param("to") Instant to);

    @Query("SELECT COUNT(b) FROM BatchJobLog b WHERE b.jobName = :jobName AND b.status = :status")
    long countByJobNameAndStatus(@Param("jobName") String jobName, @Param("status") String status);
}
