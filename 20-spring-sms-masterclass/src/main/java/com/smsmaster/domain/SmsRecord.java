package com.smsmaster.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/**
 * Persistent audit record for every outbound SMS attempt.
 */
@Entity
@Table(name = "sms_records", indexes = {
    @Index(name = "idx_sms_status",       columnList = "status"),
    @Index(name = "idx_sms_to",           columnList = "to_number"),
    @Index(name = "idx_sms_created",      columnList = "created_at"),
    @Index(name = "idx_sms_type",         columnList = "sms_type"),
    @Index(name = "idx_sms_correlation",  columnList = "correlation_id")
})
public class SmsRecord {

    @Id
    @Column(length = 36, nullable = false, updatable = false)
    private String id;

    @Column(name = "to_number", nullable = false, length = 20)
    private String toNumber;

    @Column(name = "from_number", length = 20)
    private String fromNumber;

    @Column(nullable = false, length = 1600)
    private String body;

    @Enumerated(EnumType.STRING)
    @Column(name = "sms_type", nullable = false, length = 30)
    private SmsType smsType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private SmsStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SmsProvider provider;

    /** Provider-assigned message SID / message-id. */
    @Column(name = "provider_message_id", length = 100)
    private String providerMessageId;

    /** Number of send attempts made. */
    @Column(nullable = false)
    private int attempts;

    @Column(name = "max_attempts", nullable = false)
    private int maxAttempts = 3;

    @Column(name = "last_attempted_at")
    private Instant lastAttemptedAt;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    @Column(name = "failure_reason", length = 500)
    private String failureReason;

    /** Business correlation token (e.g. order-id, user-id). */
    @Column(name = "correlation_id", length = 100)
    private String correlationId;

    /** OTP / 2FA code (stored for audit; hashed if sensitive). */
    @Column(name = "otp_code", length = 10)
    private String otpCode;

    /** OTP expiry (epoch seconds). */
    @Column(name = "otp_expires_at")
    private Instant otpExpiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @PrePersist
    void prePersist() {
        if (id == null) id = UUID.randomUUID().toString();
        createdAt  = Instant.now();
        updatedAt  = createdAt;
        if (status == null) status = SmsStatus.PENDING;
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = Instant.now();
    }

    // ── Getters / setters ────────────────────────────────────────────────

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getToNumber() { return toNumber; }
    public void setToNumber(String toNumber) { this.toNumber = toNumber; }

    public String getFromNumber() { return fromNumber; }
    public void setFromNumber(String fromNumber) { this.fromNumber = fromNumber; }

    public String getBody() { return body; }
    public void setBody(String body) { this.body = body; }

    public SmsType getSmsType() { return smsType; }
    public void setSmsType(SmsType smsType) { this.smsType = smsType; }

    public SmsStatus getStatus() { return status; }
    public void setStatus(SmsStatus status) { this.status = status; }

    public SmsProvider getProvider() { return provider; }
    public void setProvider(SmsProvider provider) { this.provider = provider; }

    public String getProviderMessageId() { return providerMessageId; }
    public void setProviderMessageId(String providerMessageId) { this.providerMessageId = providerMessageId; }

    public int getAttempts() { return attempts; }
    public void setAttempts(int attempts) { this.attempts = attempts; }

    public int getMaxAttempts() { return maxAttempts; }
    public void setMaxAttempts(int maxAttempts) { this.maxAttempts = maxAttempts; }

    public Instant getLastAttemptedAt() { return lastAttemptedAt; }
    public void setLastAttemptedAt(Instant lastAttemptedAt) { this.lastAttemptedAt = lastAttemptedAt; }

    public Instant getSentAt() { return sentAt; }
    public void setSentAt(Instant sentAt) { this.sentAt = sentAt; }

    public Instant getDeliveredAt() { return deliveredAt; }
    public void setDeliveredAt(Instant deliveredAt) { this.deliveredAt = deliveredAt; }

    public String getFailureReason() { return failureReason; }
    public void setFailureReason(String failureReason) { this.failureReason = failureReason; }

    public String getCorrelationId() { return correlationId; }
    public void setCorrelationId(String correlationId) { this.correlationId = correlationId; }

    public String getOtpCode() { return otpCode; }
    public void setOtpCode(String otpCode) { this.otpCode = otpCode; }

    public Instant getOtpExpiresAt() { return otpExpiresAt; }
    public void setOtpExpiresAt(Instant otpExpiresAt) { this.otpExpiresAt = otpExpiresAt; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
