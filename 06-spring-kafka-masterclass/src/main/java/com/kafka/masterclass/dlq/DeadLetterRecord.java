package com.kafka.masterclass.dlq;

import com.kafka.masterclass.model.OrderEvent;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * JPA entity for persisting DLQ records to the database.
 * Allows operations team to query, inspect, and replay failed messages.
 */
@Entity
@Table(name = "dead_letter_records")
public class DeadLetterRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String messageId;

    @Column(nullable = false)
    private String topic;

    @Column
    private String partitionKey;

    @Column(length = 5000)
    private String payload;

    @Column(length = 1000)
    private String errorMessage;

    @Column
    private int retryCount;

    @Column
    private String status;   // PENDING, REPLAYED, DISCARDED

    @Column
    private LocalDateTime failedAt;

    @Column
    private LocalDateTime replayedAt;

    public DeadLetterRecord() {}

    public static DeadLetterRecord from(OrderEvent order, String errorMessage) {
        DeadLetterRecord r = new DeadLetterRecord();
        r.messageId    = order.getMessageId();
        r.topic        = "orders";
        r.partitionKey = order.getOrderId();
        r.payload      = order.toString();
        r.errorMessage = errorMessage;
        r.retryCount   = order.getRetryCount();
        r.status       = "PENDING";
        r.failedAt     = LocalDateTime.now();
        return r;
    }

    public Long   getId()                      { return id; }
    public String getMessageId()               { return messageId; }
    public void   setMessageId(String v)       { this.messageId = v; }
    public String getTopic()                   { return topic; }
    public void   setTopic(String v)           { this.topic = v; }
    public String getPartitionKey()            { return partitionKey; }
    public void   setPartitionKey(String v)    { this.partitionKey = v; }
    public String getPayload()                 { return payload; }
    public void   setPayload(String v)         { this.payload = v; }
    public String getErrorMessage()            { return errorMessage; }
    public void   setErrorMessage(String v)    { this.errorMessage = v; }
    public int    getRetryCount()              { return retryCount; }
    public void   setRetryCount(int v)         { this.retryCount = v; }
    public String getStatus()                  { return status; }
    public void   setStatus(String v)          { this.status = v; }
    public LocalDateTime getFailedAt()         { return failedAt; }
    public void   setFailedAt(LocalDateTime v) { this.failedAt = v; }
    public LocalDateTime getReplayedAt()       { return replayedAt; }
    public void   setReplayedAt(LocalDateTime v){ this.replayedAt = v; }
}
