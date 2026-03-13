package com.batchmaster.controller;

import com.batchmaster.domain.BatchJobLog;
import com.batchmaster.service.BatchJobService;
import org.springframework.batch.core.JobExecution;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * REST API for managing batch jobs.
 *
 * Endpoints:
 * <pre>
 * GET    /api/batch/jobs                        — list all registered job names
 * POST   /api/batch/jobs/{jobName}/launch       — launch a job (body = extra params)
 * GET    /api/batch/jobs/{jobName}/status       — latest execution status
 * GET    /api/batch/jobs/{jobName}/executions   — list recent executions
 * GET    /api/batch/executions/{id}             — get execution by ID
 * POST   /api/batch/executions/{id}/stop        — stop a running execution
 * POST   /api/batch/executions/{id}/restart     — restart a FAILED execution
 * GET    /api/batch/logs                        — query app-level job logs
 * GET    /api/batch/logs/{jobName}              — logs for a specific job
 * </pre>
 */
@RestController
@RequestMapping("/api/batch")
public class BatchJobController {

    @Autowired
    private BatchJobService batchJobService;

    /** List all registered job names in the application context */
    @GetMapping("/jobs")
    public ResponseEntity<Set<String>> listJobs() {
        return ResponseEntity.ok(batchJobService.getRegisteredJobNames());
    }

    /** Launch a job by bean name with optional extra parameters */
    @PostMapping("/jobs/{jobName}/launch")
    public ResponseEntity<Map<String, Object>> launchJob(
            @PathVariable String jobName,
            @RequestBody(required = false) Map<String, String> params) {
        try {
            JobExecution execution = batchJobService.launchJob(jobName, params);
            Map<String, Object> response = buildExecutionMap(execution);
            return ResponseEntity.accepted().body(response);
        } catch (BeansException e) {
            return ResponseEntity.notFound().build();
        } catch (Exception e) {
            Map<String, Object> error = new HashMap<>();
            error.put("error", e.getMessage());
            return ResponseEntity.internalServerError().body(error);
        }
    }

    /** Get the latest execution status for a job */
    @GetMapping("/jobs/{jobName}/status")
    public ResponseEntity<Map<String, Object>> getJobStatus(@PathVariable String jobName) {
        JobExecution execution = batchJobService.getLastJobExecution(jobName);
        if (execution == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(buildExecutionMap(execution));
    }

    /** List recent executions for a job */
    @GetMapping("/jobs/{jobName}/executions")
    public ResponseEntity<List<Map<String, Object>>> getJobExecutions(@PathVariable String jobName) {
        List<Map<String, Object>> results = batchJobService.getJobExecutions(jobName).stream()
                .map(this::buildExecutionMap)
                .toList();
        return ResponseEntity.ok(results);
    }

    /** Get a specific execution by ID */
    @GetMapping("/executions/{id}")
    public ResponseEntity<Map<String, Object>> getExecution(@PathVariable Long id) {
        JobExecution execution = batchJobService.getJobExecution(id);
        if (execution == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(buildExecutionMap(execution));
    }

    /** Stop a running execution */
    @PostMapping("/executions/{id}/stop")
    public ResponseEntity<Map<String, Object>> stopExecution(@PathVariable Long id) {
        try {
            boolean stopped = batchJobService.stopJob(id);
            Map<String, Object> result = new HashMap<>();
            result.put("stopped", stopped);
            result.put("executionId", id);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            Map<String, Object> error = new HashMap<>();
            error.put("error", e.getMessage());
            return ResponseEntity.internalServerError().body(error);
        }
    }

    /** Restart a FAILED execution */
    @PostMapping("/executions/{id}/restart")
    public ResponseEntity<Map<String, Object>> restartExecution(@PathVariable Long id) {
        try {
            Long newExecutionId = batchJobService.restartJob(id);
            Map<String, Object> result = new HashMap<>();
            result.put("newExecutionId", newExecutionId);
            result.put("originalExecutionId", id);
            return ResponseEntity.accepted().body(result);
        } catch (Exception e) {
            Map<String, Object> error = new HashMap<>();
            error.put("error", e.getMessage());
            return ResponseEntity.internalServerError().body(error);
        }
    }

    /** Get all application-level batch job logs */
    @GetMapping("/logs")
    public ResponseEntity<List<BatchJobLog>> getAllLogs() {
        return ResponseEntity.ok(batchJobService.getJobLogs(null));
    }

    /** Get logs for a specific job */
    @GetMapping("/logs/{jobName}")
    public ResponseEntity<List<BatchJobLog>> getLogsByJob(@PathVariable String jobName) {
        return ResponseEntity.ok(batchJobService.getJobLogs(jobName));
    }

    // ── Helpers ────────────────────────────────────────────────────────────────

    private Map<String, Object> buildExecutionMap(JobExecution execution) {
        Map<String, Object> map = new HashMap<>();
        map.put("executionId", execution.getId());
        map.put("jobName", execution.getJobInstance().getJobName());
        map.put("status", execution.getStatus().name());
        map.put("exitCode", execution.getExitStatus().getExitCode());
        map.put("startTime", execution.getStartTime());
        map.put("endTime", execution.getEndTime());
        map.put("jobParameters", execution.getJobParameters().toString());

        List<Map<String, Object>> steps = execution.getStepExecutions().stream().map(step -> {
            Map<String, Object> s = new HashMap<>();
            s.put("stepName", step.getStepName());
            s.put("status", step.getStatus().name());
            s.put("readCount", step.getReadCount());
            s.put("writeCount", step.getWriteCount());
            s.put("skipCount", step.getSkipCount());
            s.put("filterCount", step.getFilterCount());
            return s;
        }).toList();
        map.put("steps", steps);
        return map;
    }
}
