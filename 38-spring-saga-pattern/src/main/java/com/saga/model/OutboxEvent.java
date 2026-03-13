package com.saga.model;

import jakarta.persistence.*;

import java.time.Instant;

/**
 * Outbox pattern: an event that must be published to Kafka is first persisted
 * in the same DB transaction as the business data. A separate publisher then
 * polls/processes the outbox and publishes to Kafka, marking the event as sent.
 *
 * <p>This guarantees at-least-once delivery even if the app crashes after the
 * DB commit but before Kafka publish.
 */
@Entity
@Table(name = "outbox_events")
public class OutboxEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(nullable = false)
    private String aggregateId;   // orderId

    @Column(nullable = false)
    private String aggregateType; // "Order"

    @Column(nullable = false)
    private String eventType;     // e.g. "OrderCreatedEvent"

    @Column(nullable = false)
    private String topic;

    @Lob
    @Column(nullable = false, columnDefinition = "CLOB")
    private String payload;       // JSON

    private boolean published = false;

    private Instant createdAt = Instant.now();
    private Instant publishedAt;

    public OutboxEvent() {}

    public OutboxEvent(String aggregateId, String aggregateType,
                       String eventType, String topic, String payload) {
        this.aggregateId = aggregateId;
        this.aggregateType = aggregateType;
        this.eventType = eventType;
        this.topic = topic;
        this.payload = payload;
    }

    public void markPublished() {
        this.published = true;
        this.publishedAt = Instant.now();
    }

    // ── Getters & Setters ─────────────────────────────────────────────────

    public String getId() { return id; }
    public String getAggregateId() { return aggregateId; }
    public String getAggregateType() { return aggregateType; }
    public String getEventType() { return eventType; }
    public String getTopic() { return topic; }
    public String getPayload() { return payload; }
    public boolean isPublished() { return published; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getPublishedAt() { return publishedAt; }

    public void setPublished(boolean published) { this.published = published; }
    public void setPublishedAt(Instant publishedAt) { this.publishedAt = publishedAt; }
}
