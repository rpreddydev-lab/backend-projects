package com.security.keycloak.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * AuditEvent — Concept: Security Audit Trail
 *
 * Every significant security event is persisted here:
 *  - Authentication success/failure
 *  - Authorization denial (403)
 *  - Sensitive data access (admin actions)
 *  - Account events (token issued, role changed)
 *
 * Why audit at the application layer (not just access logs)?
 *  - Access logs show IP + path; audit events carry user identity + business context
 *  - Queryable: "show all actions by user X in the last 24h"
 *  - Auditor-ready: exportable, tamper-evident (add HMAC if needed)
 *
 * In production, consider:
 *  - Append-only storage (no UPDATE/DELETE on audit table)
 *  - Event streaming to Kafka for SIEM integration
 *  - Separate audit database with restricted write access
 */
@Entity
@Table(name = "audit_events")
public class AuditEvent {

    public enum EventType {
        AUTH_SUCCESS, AUTH_FAILURE, ACCESS_DENIED,
        RESOURCE_READ, RESOURCE_WRITE, RESOURCE_DELETE,
        ADMIN_ACTION, TOKEN_ISSUED, TOKEN_EXPIRED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EventType eventType;

    private String username;          // principal name from JWT
    private String userId;            // sub claim (UUID, stable across username changes)
    private String ipAddress;
    private String requestPath;
    private String httpMethod;
    @Column(length = 2000)
    private String details;           // human-readable context
    private Integer responseStatus;

    @Column(nullable = false)
    private LocalDateTime timestamp;

    @PrePersist
    protected void onCreate() {
        if (timestamp == null) {
            timestamp = LocalDateTime.now();
        }
    }

    public AuditEvent() {}

    public AuditEvent(EventType eventType, String username, String userId,
                       String requestPath, String httpMethod) {
        this.eventType = eventType;
        this.username = username;
        this.userId = userId;
        this.requestPath = requestPath;
        this.httpMethod = httpMethod;
        this.timestamp = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public EventType getEventType() { return eventType; }
    public void setEventType(EventType eventType) { this.eventType = eventType; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getIpAddress() { return ipAddress; }
    public void setIpAddress(String ipAddress) { this.ipAddress = ipAddress; }
    public String getRequestPath() { return requestPath; }
    public void setRequestPath(String requestPath) { this.requestPath = requestPath; }
    public String getHttpMethod() { return httpMethod; }
    public void setHttpMethod(String httpMethod) { this.httpMethod = httpMethod; }
    public String getDetails() { return details; }
    public void setDetails(String details) { this.details = details; }
    public Integer getResponseStatus() { return responseStatus; }
    public void setResponseStatus(Integer responseStatus) { this.responseStatus = responseStatus; }
    public LocalDateTime getTimestamp() { return timestamp; }
    public void setTimestamp(LocalDateTime timestamp) { this.timestamp = timestamp; }
}
