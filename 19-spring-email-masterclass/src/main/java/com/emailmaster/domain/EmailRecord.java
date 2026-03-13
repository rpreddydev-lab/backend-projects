package com.emailmaster.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/**
 * Persistent record of every outbound email.
 *
 * <p>Tracks the full lifecycle: PENDING → SENDING → SENT | FAILED → PERMANENTLY_FAILED.
 * Used for audit, retry scheduling, and metrics.
 */
@Entity
@Table(name = "email_records", indexes = {
    @Index(name = "idx_email_status",     columnList = "status"),
    @Index(name = "idx_email_recipient",  columnList = "recipient"),
    @Index(name = "idx_email_created_at", columnList = "created_at"),
    @Index(name = "idx_email_type",       columnList = "email_type")
})
public class EmailRecord {

    @Id
    @Column(nullable = false, updatable = false, length = 36)
    private String id;

    @Column(nullable = false, length = 320)
    private String recipient;

    @Column(length = 1000)
    private String ccList;

    @Column(length = 1000)
    private String bccList;

    @Column(nullable = false, length = 998)
    private String subject;

    /** First 2000 chars of body (for audit purposes). */
    @Column(length = 2000)
    private String bodyPreview;

    @Enumerated(EnumType.STRING)
    @Column(name = "email_type", nullable = false, length = 40)
    private EmailType emailType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EmailStatus status;

    /** Number of send attempts made. */
    @Column(nullable = false)
    private int attempts = 0;

    /** Maximum allowed attempts before moving to PERMANENTLY_FAILED. */
    @Column(nullable = false)
    private int maxAttempts = 3;

    /** Timestamp of the last send attempt. */
    @Column(name = "last_attempted_at")
    private Instant lastAttemptedAt;

    /** Timestamp when the email was successfully sent. */
    @Column(name = "sent_at")
    private Instant sentAt;

    /** Human-readable reason for the last failure. */
    @Column(name = "failure_reason", length = 1000)
    private String failureReason;

    /** Optional: template name used, if any. */
    @Column(name = "template_name", length = 64)
    private String templateName;

    /** Optional: correlation ID from the calling service. */
    @Column(name = "correlation_id", length = 64)
    private String correlationId;

    /** Whether this email has one or more attachments. */
    @Column(name = "has_attachments")
    private boolean hasAttachments = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void prePersist() {
        if (this.id == null) this.id = UUID.randomUUID().toString();
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.status == null) this.status = EmailStatus.PENDING;
    }

    @PreUpdate
    void preUpdate() {
        this.updatedAt = Instant.now();
    }

    // ── Getters & Setters ──────────────────────────────────────────────────

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getRecipient() { return recipient; }
    public void setRecipient(String recipient) { this.recipient = recipient; }

    public String getCcList() { return ccList; }
    public void setCcList(String ccList) { this.ccList = ccList; }

    public String getBccList() { return bccList; }
    public void setBccList(String bccList) { this.bccList = bccList; }

    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }

    public String getBodyPreview() { return bodyPreview; }
    public void setBodyPreview(String bodyPreview) { this.bodyPreview = bodyPreview; }

    public EmailType getEmailType() { return emailType; }
    public void setEmailType(EmailType emailType) { this.emailType = emailType; }

    public EmailStatus getStatus() { return status; }
    public void setStatus(EmailStatus status) { this.status = status; }

    public int getAttempts() { return attempts; }
    public void setAttempts(int attempts) { this.attempts = attempts; }

    public int getMaxAttempts() { return maxAttempts; }
    public void setMaxAttempts(int maxAttempts) { this.maxAttempts = maxAttempts; }

    public Instant getLastAttemptedAt() { return lastAttemptedAt; }
    public void setLastAttemptedAt(Instant lastAttemptedAt) { this.lastAttemptedAt = lastAttemptedAt; }

    public Instant getSentAt() { return sentAt; }
    public void setSentAt(Instant sentAt) { this.sentAt = sentAt; }

    public String getFailureReason() { return failureReason; }
    public void setFailureReason(String failureReason) { this.failureReason = failureReason; }

    public String getTemplateName() { return templateName; }
    public void setTemplateName(String templateName) { this.templateName = templateName; }

    public String getCorrelationId() { return correlationId; }
    public void setCorrelationId(String correlationId) { this.correlationId = correlationId; }

    public boolean isHasAttachments() { return hasAttachments; }
    public void setHasAttachments(boolean hasAttachments) { this.hasAttachments = hasAttachments; }

    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
