package com.scheduling.masterclass.controller;

import com.scheduling.masterclass.quartz.QuartzSchedulerService;
import org.quartz.Job;
import org.quartz.JobDataMap;
import org.quartz.SchedulerException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST API for managing Quartz jobs at runtime.
 */
@RestController
@RequestMapping("/api/quartz")
public class QuartzController {

    private final QuartzSchedulerService quartzSchedulerService;

    public QuartzController(QuartzSchedulerService quartzSchedulerService) {
        this.quartzSchedulerService = quartzSchedulerService;
    }

    // ─── List ────────────────────────────────────────────────────────────────

    /** GET /api/quartz/jobs — return names of all scheduled Quartz jobs */
    @GetMapping("/jobs")
    public ResponseEntity<List<String>> getAllJobs() throws SchedulerException {
        return ResponseEntity.ok(quartzSchedulerService.getAllJobNames());
    }

    /** GET /api/quartz/jobs/{name}/{group}/status — check if a job is scheduled */
    @GetMapping("/jobs/{name}/{group}/status")
    public ResponseEntity<Map<String, Object>> getStatus(
            @PathVariable String name,
            @PathVariable String group) throws SchedulerException {
        boolean scheduled = quartzSchedulerService.isJobScheduled(name, group);
        return ResponseEntity.ok(Map.of(
                "jobName", name,
                "group", group,
                "scheduled", scheduled
        ));
    }

    // ─── Schedule ────────────────────────────────────────────────────────────

    /**
     * POST /api/quartz/schedule/now
     * Body: { "jobClass": "com.scheduling.masterclass.quartz.ReportGenerationJob",
     *         "jobName": "onDemandReport", "group": "onDemand",
     *         "data": { "reportType": "ADHOC" } }
     *
     * Schedules an immediate one-shot Quartz job.
     */
    @PostMapping("/schedule/now")
    @SuppressWarnings("unchecked")
    public ResponseEntity<Map<String, String>> scheduleNow(@RequestBody Map<String, Object> request) {
        try {
            String jobClassName = (String) request.get("jobClass");
            String jobName = (String) request.get("jobName");
            String group = (String) request.getOrDefault("group", "api");
            Map<String, Object> data = (Map<String, Object>) request.getOrDefault("data", Map.of());

            Class<? extends Job> jobClass = resolveJobClass(jobClassName);
            JobDataMap jobDataMap = new JobDataMap(data);
            quartzSchedulerService.scheduleNow(jobClass, jobName, group, jobDataMap);
            return ResponseEntity.ok(Map.of("status", "scheduled", "jobName", jobName));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * POST /api/quartz/schedule/cron
     * Body: { "jobClass": "...", "jobName": "...", "group": "...",
     *         "cronExpression": "0/30 * * * * ?", "data": {} }
     */
    @PostMapping("/schedule/cron")
    @SuppressWarnings("unchecked")
    public ResponseEntity<Map<String, String>> scheduleCron(@RequestBody Map<String, Object> request) {
        try {
            String jobClassName = (String) request.get("jobClass");
            String jobName = (String) request.get("jobName");
            String group = (String) request.getOrDefault("group", "api");
            String cron = (String) request.get("cronExpression");
            Map<String, Object> data = (Map<String, Object>) request.getOrDefault("data", Map.of());

            Class<? extends Job> jobClass = resolveJobClass(jobClassName);
            JobDataMap jobDataMap = new JobDataMap(data);
            quartzSchedulerService.scheduleCron(jobClass, jobName, group, cron, jobDataMap);
            return ResponseEntity.ok(Map.of("status", "scheduled", "jobName", jobName, "cron", cron));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * POST /api/quartz/schedule/interval
     * Body: { "jobClass": "...", "jobName": "...", "group": "...",
     *         "intervalMs": 60000, "repeatCount": -1, "data": {} }
     *
     * repeatCount = -1 → REPEAT_INDEFINITELY
     */
    @PostMapping("/schedule/interval")
    @SuppressWarnings("unchecked")
    public ResponseEntity<Map<String, String>> scheduleInterval(@RequestBody Map<String, Object> request) {
        try {
            String jobClassName = (String) request.get("jobClass");
            String jobName = (String) request.get("jobName");
            String group = (String) request.getOrDefault("group", "api");
            long intervalMs = ((Number) request.get("intervalMs")).longValue();
            int repeatCount = ((Number) request.getOrDefault("repeatCount", -1)).intValue();
            Map<String, Object> data = (Map<String, Object>) request.getOrDefault("data", Map.of());

            Class<? extends Job> jobClass = resolveJobClass(jobClassName);
            JobDataMap jobDataMap = new JobDataMap(data);
            quartzSchedulerService.scheduleInterval(jobClass, jobName, group, intervalMs, repeatCount, jobDataMap);
            return ResponseEntity.ok(Map.of("status", "scheduled", "jobName", jobName));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // ─── Control ─────────────────────────────────────────────────────────────

    /** POST /api/quartz/jobs/{name}/{group}/pause */
    @PostMapping("/jobs/{name}/{group}/pause")
    public ResponseEntity<Map<String, String>> pause(
            @PathVariable String name, @PathVariable String group) {
        try {
            quartzSchedulerService.pauseJob(name, group);
            return ResponseEntity.ok(Map.of("status", "paused", "jobName", name));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    /** POST /api/quartz/jobs/{name}/{group}/resume */
    @PostMapping("/jobs/{name}/{group}/resume")
    public ResponseEntity<Map<String, String>> resume(
            @PathVariable String name, @PathVariable String group) {
        try {
            quartzSchedulerService.resumeJob(name, group);
            return ResponseEntity.ok(Map.of("status", "resumed", "jobName", name));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    /** DELETE /api/quartz/jobs/{name}/{group} */
    @DeleteMapping("/jobs/{name}/{group}")
    public ResponseEntity<Map<String, String>> delete(
            @PathVariable String name, @PathVariable String group) {
        try {
            quartzSchedulerService.deleteJob(name, group);
            return ResponseEntity.ok(Map.of("status", "deleted", "jobName", name));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // ─── Helper ──────────────────────────────────────────────────────────────

    @SuppressWarnings("unchecked")
    private Class<? extends Job> resolveJobClass(String className) throws ClassNotFoundException {
        return (Class<? extends Job>) Class.forName(className);
    }
}
