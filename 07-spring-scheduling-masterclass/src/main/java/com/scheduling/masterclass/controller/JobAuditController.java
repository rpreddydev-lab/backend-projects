package com.scheduling.masterclass.controller;

import com.scheduling.masterclass.domain.JobExecutionLog;
import com.scheduling.masterclass.domain.JobExecutionLog.Status;
import com.scheduling.masterclass.service.JobAuditService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

/**
 * REST API for querying job execution audit logs.
 */
@RestController
@RequestMapping("/api/jobs")
public class JobAuditController {

    private final JobAuditService jobAuditService;

    public JobAuditController(JobAuditService jobAuditService) {
        this.jobAuditService = jobAuditService;
    }

    // ─── Read ────────────────────────────────────────────────────────────────

    /** GET /api/jobs — return all job execution logs */
    @GetMapping
    public ResponseEntity<List<JobExecutionLog>> getAll() {
        return ResponseEntity.ok(jobAuditService.findAll());
    }

    /** GET /api/jobs/{jobName} — logs for a specific job */
    @GetMapping("/{jobName}")
    public ResponseEntity<List<JobExecutionLog>> getByJobName(@PathVariable String jobName) {
        return ResponseEntity.ok(jobAuditService.findByJobName(jobName));
    }

    /** GET /api/jobs/status/{status} — logs filtered by status (RUNNING/SUCCESS/FAILED/SKIPPED) */
    @GetMapping("/status/{status}")
    public ResponseEntity<List<JobExecutionLog>> getByStatus(@PathVariable Status status) {
        return ResponseEntity.ok(jobAuditService.findByStatus(status));
    }

    /**
     * GET /api/jobs/range?from=...&to=...
     * Date range query. Accepts ISO-8601 LocalDateTime strings.
     *
     * Example: /api/jobs/range?from=2024-01-01T00:00:00&to=2024-12-31T23:59:59
     */
    @GetMapping("/range")
    public ResponseEntity<List<JobExecutionLog>> getByDateRange(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to) {
        Instant fromInstant = from.toInstant(ZoneOffset.UTC);
        Instant toInstant = to.toInstant(ZoneOffset.UTC);
        return ResponseEntity.ok(jobAuditService.findByDateRange(fromInstant, toInstant));
    }

    // ─── Stats ───────────────────────────────────────────────────────────────

    /** GET /api/jobs/stats — aggregated stats per job (count, avgDurationMs) */
    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getStats() {
        return ResponseEntity.ok(jobAuditService.getJobStats());
    }

    /**
     * GET /api/jobs/{jobName}/counts
     * Returns success and failure counts for a given job.
     */
    @GetMapping("/{jobName}/counts")
    public ResponseEntity<Map<String, Long>> getCounts(@PathVariable String jobName) {
        return ResponseEntity.ok(Map.of(
                "successes", jobAuditService.countSuccesses(jobName),
                "failures", jobAuditService.countFailures(jobName)
        ));
    }

    // ─── Delete ──────────────────────────────────────────────────────────────

    /** DELETE /api/jobs/{jobName} — remove all audit logs for a job */
    @DeleteMapping("/{jobName}")
    public ResponseEntity<Void> deleteByJobName(@PathVariable String jobName) {
        jobAuditService.deleteByJobName(jobName);
        return ResponseEntity.noContent().build();
    }

    /** DELETE /api/jobs — remove ALL audit logs (admin) */
    @DeleteMapping
    public ResponseEntity<Void> deleteAll() {
        jobAuditService.deleteAll();
        return ResponseEntity.noContent().build();
    }
}
