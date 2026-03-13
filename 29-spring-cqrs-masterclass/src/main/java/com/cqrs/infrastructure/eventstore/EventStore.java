package com.cqrs.infrastructure.eventstore;

import com.cqrs.cqrs.DomainEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * EventStore — append-only persistent log of all domain events.
 *
 * Core event sourcing concept:
 *   - Every state change is recorded as an immutable event
 *   - Aggregate state can be reconstructed by replaying events in order
 *   - The event log is the single source of truth
 *
 * This implementation uses JPA for persistence. In production,
 * EventStoreDB or Kafka topics are common alternatives.
 */
@Service
@Transactional
public class EventStore {

    private static final Logger log = LoggerFactory.getLogger(EventStore.class);

    private final StoredEventRepository storedEventRepository;
    private final ObjectMapper objectMapper;

    public EventStore(StoredEventRepository storedEventRepository) {
        this.storedEventRepository = storedEventRepository;
        this.objectMapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }

    /**
     * Append a domain event to the store.
     * The sequence number is auto-incremented per aggregate.
     */
    public StoredEvent append(DomainEvent event, String aggregateType) {
        long nextSequence = storedEventRepository.countByAggregateId(event.getAggregateId());
        String payload = serialize(event);
        StoredEvent stored = new StoredEvent(
                event.getAggregateId(), aggregateType,
                event.getEventType(), payload, nextSequence);
        StoredEvent saved = storedEventRepository.save(stored);
        log.debug("Stored event {} for aggregate {} seq={}", event.getEventType(), event.getAggregateId(), nextSequence);
        return saved;
    }

    /** Load all events for an aggregate in replay order. */
    @Transactional(readOnly = true)
    public List<StoredEvent> loadEvents(String aggregateId) {
        return storedEventRepository.findByAggregateIdOrderBySequenceNumberAsc(aggregateId);
    }

    /** Load all events of a given type. */
    @Transactional(readOnly = true)
    public List<StoredEvent> loadEventsByType(String eventType) {
        return storedEventRepository.findByEventTypeOrderByOccurredAtAsc(eventType);
    }

    /** Total events persisted (useful for metrics/testing). */
    @Transactional(readOnly = true)
    public long countAll() {
        return storedEventRepository.count();
    }

    private String serialize(DomainEvent event) {
        try {
            return objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException e) {
            log.warn("Could not serialize event {}: {}", event.getEventType(), e.getMessage());
            return "{\"error\":\"serialization_failed\"}";
        }
    }
}
