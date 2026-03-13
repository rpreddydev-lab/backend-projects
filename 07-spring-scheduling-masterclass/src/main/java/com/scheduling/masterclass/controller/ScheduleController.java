package com.scheduling.masterclass.controller;

import com.scheduling.masterclass.domain.ScheduledTaskConfig;
import com.scheduling.masterclass.service.ScheduledTaskManagementService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST API for managing dynamic scheduled tasks.
 */
@RestController
@RequestMapping("/api/schedules")
public class ScheduleController {

    private final ScheduledTaskManagementService managementService;

    public ScheduleController(ScheduledTaskManagementService managementService) {
        this.managementService = managementService;
    }

    // ─── List ────────────────────────────────────────────────────────────────

    /** GET /api/schedules — return all task configs */
    @GetMapping
    public ResponseEntity<List<ScheduledTaskConfig>> getAll() {
        return ResponseEntity.ok(managementService.findAll());
    }

    /** GET /api/schedules/active — return names of currently running dynamic tasks */
    @GetMapping("/active")
    public ResponseEntity<List<String>> getActive() {
        return ResponseEntity.ok(managementService.getActiveTaskNames());
    }

    /** GET /api/schedules/{id} — return task config by id */
    @GetMapping("/{id}")
    public ResponseEntity<ScheduledTaskConfig> getById(@PathVariable Long id) {
        return ResponseEntity.ok(managementService.findById(id));
    }

    // ─── Create ──────────────────────────────────────────────────────────────

    /** POST /api/schedules — create and schedule a new task */
    @PostMapping
    public ResponseEntity<ScheduledTaskConfig> create(
            @Valid @RequestBody ScheduledTaskConfig config) {
        ScheduledTaskConfig created = managementService.createTask(config);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    // ─── Update ──────────────────────────────────────────────────────────────

    /** PUT /api/schedules/{id} — update and reschedule a task */
    @PutMapping("/{id}")
    public ResponseEntity<ScheduledTaskConfig> update(
            @PathVariable Long id,
            @Valid @RequestBody ScheduledTaskConfig config) {
        return ResponseEntity.ok(managementService.updateTask(id, config));
    }

    // ─── Enable / Disable ───────────────────────────────────────────────────

    /** POST /api/schedules/{id}/enable — enable a previously disabled task */
    @PostMapping("/{id}/enable")
    public ResponseEntity<ScheduledTaskConfig> enable(@PathVariable Long id) {
        return ResponseEntity.ok(managementService.enableTask(id));
    }

    /** POST /api/schedules/{id}/disable — stop and disable a running task */
    @PostMapping("/{id}/disable")
    public ResponseEntity<ScheduledTaskConfig> disable(@PathVariable Long id) {
        return ResponseEntity.ok(managementService.disableTask(id));
    }

    // ─── Status ──────────────────────────────────────────────────────────────

    /** GET /api/schedules/{id}/status — check if a task is currently running */
    @GetMapping("/{id}/status")
    public ResponseEntity<Map<String, Object>> status(@PathVariable Long id) {
        ScheduledTaskConfig config = managementService.findById(id);
        boolean active = managementService.isActive(config.getTaskName());
        return ResponseEntity.ok(Map.of(
                "id", config.getId(),
                "taskName", config.getTaskName(),
                "enabled", config.getEnabled(),
                "active", active
        ));
    }

    // ─── Delete ──────────────────────────────────────────────────────────────

    /** DELETE /api/schedules/{id} — cancel and delete a task */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        managementService.deleteTask(id);
        return ResponseEntity.noContent().build();
    }
}
