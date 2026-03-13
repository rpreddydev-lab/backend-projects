package com.scheduling.masterclass.repository;

import com.scheduling.masterclass.domain.JobExecutionLog;
import com.scheduling.masterclass.domain.JobExecutionLog.Status;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface JobExecutionLogRepository extends JpaRepository<JobExecutionLog, Long> {

    List<JobExecutionLog> findByJobNameOrderByStartedAtDesc(String jobName);

    List<JobExecutionLog> findByStatus(Status status);

    List<JobExecutionLog> findByStartedAtBetweenOrderByStartedAtDesc(Instant from, Instant to);

    @Query("SELECT j FROM JobExecutionLog j WHERE j.jobName = :name ORDER BY j.startedAt DESC")
    List<JobExecutionLog> findLatestByJobName(@Param("name") String name);

    @Query("SELECT COUNT(j) FROM JobExecutionLog j WHERE j.jobName = :name AND j.status = :status")
    long countByJobNameAndStatus(@Param("name") String name, @Param("status") Status status);

    @Query("SELECT j.jobName, COUNT(j), AVG(j.durationMs) " +
           "FROM JobExecutionLog j GROUP BY j.jobName")
    List<Object[]> findJobStats();

    void deleteByJobName(String jobName);
}
