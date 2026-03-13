package com.eventsourcing.domain;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import jakarta.persistence.*;
import lombok.*;

import java.io.IOException;
import java.time.LocalDateTime;

/**
 * JPA entity representing a single event in the event store.
 * The {@code payload} column stores the event data as JSON.
 */
@Entity
@Table(name = "account_events")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AccountEvent {

    private static final ObjectMapper MAPPER;

    static {
        MAPPER = new ObjectMapper();
        // Auto-discovers JavaTimeModule, ParameterNamesModule, etc. from classpath
        MAPPER.findAndRegisterModules();
        // Serialise dates as ISO strings, not numeric timestamps
        MAPPER.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        // Tolerate unknown fields — forward-compatible schema evolution
        MAPPER.configure(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "aggregate_id", nullable = false, length = 36)
    private String aggregateId;

    @Column(name = "event_type", nullable = false, length = 100)
    private String eventType;

    @Column(name = "payload", nullable = false, columnDefinition = "TEXT")
    private String payload;

    @Column(name = "sequence_no", nullable = false)
    private long sequenceNo;

    @Column(name = "occurred_at", nullable = false)
    private LocalDateTime occurredAt;

    @PrePersist
    void prePersist() {
        if (occurredAt == null) occurredAt = LocalDateTime.now();
    }

    /** Deserialise the JSON payload into the given class. */
    public <T> T payloadAs(Class<T> type) {
        try {
            return MAPPER.readValue(payload, type);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot deserialize event payload for type " + type.getSimpleName(), e);
        }
    }

    /** Serialise a payload object to JSON. */
    public static String toJson(Object payload) {
        try {
            return MAPPER.writeValueAsString(payload);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot serialize event payload", e);
        }
    }
}
