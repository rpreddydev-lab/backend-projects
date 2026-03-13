package com.saga.model;

import jakarta.persistence.*;

import java.time.Instant;

/**
 * Immutable audit log entry for every saga state transition.
 *
 * <p>Provides a complete audit trail: what happened, when, and why.
 */
@Entity
@Table(name = "saga_log")
public class SagaLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String orderId;

    @Column(nullable = false)
    private String correlationId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = true)
    private SagaState fromState;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SagaState toState;

    private String stepName;
    private String details;
    private boolean success;

    @Column(nullable = false)
    private Instant occurredAt = Instant.now();

    public SagaLog() {}

    public SagaLog(String orderId, String correlationId,
                   SagaState fromState, SagaState toState,
                   String stepName, String details, boolean success) {
        this.orderId = orderId;
        this.correlationId = correlationId;
        this.fromState = fromState;
        this.toState = toState;
        this.stepName = stepName;
        this.details = details;
        this.success = success;
    }

    // ── Getters ───────────────────────────────────────────────────────────

    public Long getId() { return id; }
    public String getOrderId() { return orderId; }
    public String getCorrelationId() { return correlationId; }
    public SagaState getFromState() { return fromState; }
    public SagaState getToState() { return toState; }
    public String getStepName() { return stepName; }
    public String getDetails() { return details; }
    public boolean isSuccess() { return success; }
    public Instant getOccurredAt() { return occurredAt; }
}
