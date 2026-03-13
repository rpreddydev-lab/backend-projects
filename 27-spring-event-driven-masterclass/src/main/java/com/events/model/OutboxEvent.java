package com.events.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * OutboxEvent — part of the Transactional Outbox Pattern.
 *
 * When an Order is created/updated, an OutboxEvent row is inserted in the
 * SAME database transaction. A scheduled relay picks up unpublished rows
 * and "publishes" them (here: logs + marks published). In production this
 * relay would forward to Kafka/RabbitMQ/SNS.
 *
 * Benefits:
 * - Event durability (no message lost even if broker is temporarily unavailable)
 * - Exactly-once delivery guarantee within the same DB transaction
 * - At-least-once delivery to the broker via idempotent relay
 */
@Entity
@Table(name = "outbox_events")
public class OutboxEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String aggregateType;   // e.g. "Order"

    @Column(nullable = false)
    private String aggregateId;     // e.g. order ID as string

    @Column(nullable = false)
    private String eventType;       // e.g. "OrderCreated"

    @Column(columnDefinition = "TEXT", nullable = false)
    private String payload;         // JSON representation of event data

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime publishedAt;

    @Column(nullable = false)
    private boolean published;

    protected OutboxEvent() {}

    public OutboxEvent(String aggregateType, String aggregateId,
                       String eventType, String payload) {
        this.aggregateType = aggregateType;
        this.aggregateId = aggregateId;
        this.eventType = eventType;
        this.payload = payload;
        this.createdAt = LocalDateTime.now();
        this.published = false;
    }

    public void markPublished() {
        this.published = true;
        this.publishedAt = LocalDateTime.now();
    }

    // Getters
    public Long getId()                   { return id; }
    public String getAggregateType()      { return aggregateType; }
    public String getAggregateId()        { return aggregateId; }
    public String getEventType()          { return eventType; }
    public String getPayload()            { return payload; }
    public LocalDateTime getCreatedAt()   { return createdAt; }
    public LocalDateTime getPublishedAt() { return publishedAt; }
    public boolean isPublished()          { return published; }
}
