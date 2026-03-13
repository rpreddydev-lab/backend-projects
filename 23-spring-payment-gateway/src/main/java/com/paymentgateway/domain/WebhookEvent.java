package com.paymentgateway.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "webhook_events", indexes = {
    @Index(name = "idx_webhook_provider", columnList = "provider"),
    @Index(name = "idx_webhook_event_type", columnList = "eventType"),
    @Index(name = "idx_webhook_provider_event_id", columnList = "providerEventId", unique = true),
    @Index(name = "idx_webhook_payment_id", columnList = "paymentId"),
    @Index(name = "idx_webhook_processed", columnList = "processed"),
    @Index(name = "idx_webhook_created_at", columnList = "createdAt")
})
public class WebhookEvent {

    @Id
    @Column(length = 36, nullable = false, updatable = false)
    private String id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentProvider provider;

    @Column(length = 100)
    private String providerEventId;

    @Column(nullable = false, length = 100)
    private String eventType;

    @Column(length = 36)
    private String paymentId;

    /** Raw payload as received */
    @Column(columnDefinition = "TEXT", nullable = false)
    private String rawPayload;

    @Column(length = 500)
    private String signature;

    private boolean processed = false;
    private boolean signatureValid = false;

    @Column(length = 500)
    private String processingError;

    private int processingAttempts = 0;

    private Instant processedAt;

    @Column(updatable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        if (id == null) id = UUID.randomUUID().toString();
        createdAt = Instant.now();
    }

    // ---- Getters & Setters ----

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public PaymentProvider getProvider() { return provider; }
    public void setProvider(PaymentProvider provider) { this.provider = provider; }

    public String getProviderEventId() { return providerEventId; }
    public void setProviderEventId(String providerEventId) { this.providerEventId = providerEventId; }

    public String getEventType() { return eventType; }
    public void setEventType(String eventType) { this.eventType = eventType; }

    public String getPaymentId() { return paymentId; }
    public void setPaymentId(String paymentId) { this.paymentId = paymentId; }

    public String getRawPayload() { return rawPayload; }
    public void setRawPayload(String rawPayload) { this.rawPayload = rawPayload; }

    public String getSignature() { return signature; }
    public void setSignature(String signature) { this.signature = signature; }

    public boolean isProcessed() { return processed; }
    public void setProcessed(boolean processed) { this.processed = processed; }

    public boolean isSignatureValid() { return signatureValid; }
    public void setSignatureValid(boolean signatureValid) { this.signatureValid = signatureValid; }

    public String getProcessingError() { return processingError; }
    public void setProcessingError(String processingError) { this.processingError = processingError; }

    public int getProcessingAttempts() { return processingAttempts; }
    public void setProcessingAttempts(int processingAttempts) { this.processingAttempts = processingAttempts; }

    public Instant getProcessedAt() { return processedAt; }
    public void setProcessedAt(Instant processedAt) { this.processedAt = processedAt; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
