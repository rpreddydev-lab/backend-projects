package com.outbox.domain;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * The Outbox Event entity.
 *
 * <p>The Transactional Outbox Pattern solves the dual-write problem in event-driven systems:
 * instead of writing to the DB AND publishing to Kafka in two separate operations (which can
 * fail independently), we write BOTH within a single local transaction. A separate poller
 * then publishes unprocessed events to the message broker, guaranteeing at-least-once delivery.</p>
 */
@Entity
@Table(name = "outbox_events",
        indexes = @Index(name = "idx_outbox_processed", columnList = "processed, created_at"))
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OutboxEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Aggregate type that generated the event (e.g., "Order").
     */
    @Column(nullable = false)
    private String aggregateType;

    /**
     * Aggregate ID (e.g., orderId).
     */
    @Column(nullable = false)
    private String aggregateId;

    /**
     * Event type name (e.g., "ORDER_PLACED", "ORDER_CANCELLED").
     */
    @Column(nullable = false)
    private String eventType;

    /**
     * JSON payload of the event.
     */
    @Column(nullable = false, columnDefinition = "TEXT")
    private String payload;

    /**
     * Whether this event has been published to the message broker.
     */
    @Column(nullable = false)
    @Builder.Default
    private boolean processed = false;

    /**
     * Number of failed publish attempts. Incremented on each retry.
     * Events that exceed {@link #MAX_RETRIES} are moved to dead-letter status.
     */
    @Column(nullable = false)
    @Builder.Default
    private int retryCount = 0;

    /** Maximum publish attempts before an event is considered dead-letter. */
    public static final int MAX_RETRIES = 5;

    /**
     * When the event was processed (null if not yet processed).
     */
    private LocalDateTime processedAt;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void prePersist() {
        createdAt = LocalDateTime.now();
    }

    // Targeted setters — only fields the poller mutates after initial insert
    public void setProcessed(boolean processed) { this.processed = processed; }
    public void setProcessedAt(LocalDateTime processedAt) { this.processedAt = processedAt; }
    public void setRetryCount(int retryCount) { this.retryCount = retryCount; }
}
