package com.events.controller;

import com.events.model.AuditLog;
import com.events.model.OutboxEvent;
import com.events.repository.AuditLogRepository;
import com.events.repository.OutboxEventRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * ObservabilityController — read-only endpoints to inspect outbox and audit logs.
 */
@RestController
@RequestMapping("/api")
public class ObservabilityController {

    private final OutboxEventRepository outboxEventRepository;
    private final AuditLogRepository auditLogRepository;

    public ObservabilityController(OutboxEventRepository outboxEventRepository,
                                    AuditLogRepository auditLogRepository) {
        this.outboxEventRepository = outboxEventRepository;
        this.auditLogRepository = auditLogRepository;
    }

    @GetMapping("/outbox")
    public List<OutboxEvent> getOutboxEvents() {
        return outboxEventRepository.findAll();
    }

    @GetMapping("/outbox/pending")
    public List<OutboxEvent> getPendingOutboxEvents() {
        return outboxEventRepository.findByPublishedFalseOrderByCreatedAtAsc();
    }

    @GetMapping("/audit")
    public List<AuditLog> getAuditLogs() {
        return auditLogRepository.findAll();
    }
}
