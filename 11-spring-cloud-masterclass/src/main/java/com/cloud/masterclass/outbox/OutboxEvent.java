package com.cloud.masterclass.outbox;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Outbox Event — persisted in the SAME DB transaction as the business entity.
 *
 * <p><strong>Transactional Outbox Pattern:</strong>
 * Instead of publishing to Kafka directly inside a JPA transaction (which would
 * create a dual-write problem), we write an {@code OutboxEvent} row atomically
 * with the order row. A separate {@link OutboxRelay} then reads unpublished events
 * and publishes them to Kafka, marking them PUBLISHED on success.
 *
 * <pre>
 * DB Transaction:
 *   INSERT INTO orders ...
 *   INSERT INTO outbox_events ...   ← same ACID transaction
 *
 * Separate thread (OutboxRelay):
 *   SELECT * FROM outbox_events WHERE status = 'PENDING'
 *   → kafkaProducer.publish(event)
 *   UPDATE outbox_events SET status = 'PUBLISHED'
 * </pre>
 *
 * <p>This guarantees: if the DB commit succeeds, the event WILL eventually
 * be published to Kafka (at-least-once). No event is lost even if the JVM
 * crashes between the DB write and the Kafka publish.
 */
@Entity
@Table(
    name = "outbox_events",
    indexes = {
        @Index(name = "idx_outbox_status_created", columnList = "status, createdAt"),
        @Index(name = "idx_outbox_event_id",       columnList = "eventId",   unique = true)
    }
)
public class OutboxEvent {

    public enum Status { PENDING, PUBLISHED, FAILED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** UUID — used as Kafka message key; consumers use this for idempotency */
    @Column(nullable = false, unique = true, length = 36)
    private String eventId;

    /** Domain object type, e.g. "Order" */
    @Column(nullable = false, length = 50)
    private String aggregateType;

    /** Domain object ID, e.g. orderReference */
    @Column(nullable = false, length = 36)
    private String aggregateId;

    /** Event type constant, e.g. "ORDER_CREATED" */
    @Column(nullable = false, length = 100)
    private String eventType;

    /** Full JSON payload of the OrderEvent */
    @Column(nullable = false, columnDefinition = "TEXT")
    private String payload;

    /** Target Kafka topic */
    @Column(nullable = false, length = 100)
    private String topic;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.PENDING;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant publishedAt;

    @Column(nullable = false)
    private int retryCount = 0;

    @Column(columnDefinition = "TEXT")
    private String lastError;

    @PrePersist
    protected void onCreate() {
        this.createdAt = Instant.now();
    }

    // Builder
    public static Builder builder() { return new Builder(); }

    public static final class Builder {
        private String eventId;
        private String aggregateType;
        private String aggregateId;
        private String eventType;
        private String payload;
        private String topic;

        public Builder eventId(String v)        { this.eventId = v; return this; }
        public Builder aggregateType(String v)  { this.aggregateType = v; return this; }
        public Builder aggregateId(String v)    { this.aggregateId = v; return this; }
        public Builder eventType(String v)      { this.eventType = v; return this; }
        public Builder payload(String v)        { this.payload = v; return this; }
        public Builder topic(String v)          { this.topic = v; return this; }
        public OutboxEvent build() {
            OutboxEvent e = new OutboxEvent();
            e.eventId       = eventId;
            e.aggregateType = aggregateType;
            e.aggregateId   = aggregateId;
            e.eventType     = eventType;
            e.payload       = payload;
            e.topic         = topic;
            return e;
        }
    }

    protected OutboxEvent() {}

    // Getters
    public Long getId()            { return id; }
    public String getEventId()     { return eventId; }
    public String getAggregateType() { return aggregateType; }
    public String getAggregateId() { return aggregateId; }
    public String getEventType()   { return eventType; }
    public String getPayload()     { return payload; }
    public String getTopic()       { return topic; }
    public Status getStatus()      { return status; }
    public Instant getCreatedAt()  { return createdAt; }
    public Instant getPublishedAt(){ return publishedAt; }
    public int getRetryCount()     { return retryCount; }
    public String getLastError()   { return lastError; }

    // Setters used by OutboxRelay
    public void markPublished() {
        this.status      = Status.PUBLISHED;
        this.publishedAt = Instant.now();
    }
    public void markFailed(String error) {
        this.retryCount++;
        this.lastError = error;
        if (this.retryCount >= 5) {
            this.status = Status.FAILED;
        }
    }
}
