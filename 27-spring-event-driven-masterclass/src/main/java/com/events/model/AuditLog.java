package com.events.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * AuditLog — captures a record of every significant domain event that occurred.
 * Written by the AuditListener in response to application events.
 */
@Entity
@Table(name = "audit_logs")
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String eventType;

    @Column(nullable = false)
    private String description;

    @Column(nullable = false, updatable = false)
    private LocalDateTime occurredAt;

    protected AuditLog() {}

    public AuditLog(String eventType, String description) {
        this.eventType = eventType;
        this.description = description;
        this.occurredAt = LocalDateTime.now();
    }

    public Long getId()                  { return id; }
    public String getEventType()         { return eventType; }
    public String getDescription()       { return description; }
    public LocalDateTime getOccurredAt() { return occurredAt; }
}
