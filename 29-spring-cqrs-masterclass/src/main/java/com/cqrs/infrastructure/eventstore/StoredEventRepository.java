package com.cqrs.infrastructure.eventstore;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface StoredEventRepository extends JpaRepository<StoredEvent, Long> {

    /** All events for a specific aggregate, in replay order. */
    List<StoredEvent> findByAggregateIdOrderBySequenceNumberAsc(String aggregateId);

    /** All events of a given type across all aggregates. */
    List<StoredEvent> findByEventTypeOrderByOccurredAtAsc(String eventType);

    /** Count events for an aggregate (used to compute next sequence number). */
    long countByAggregateId(String aggregateId);

    /** All events for a given aggregate type. */
    List<StoredEvent> findByAggregateTypeOrderByOccurredAtAsc(String aggregateType);

    @Query("SELECT se FROM StoredEvent se WHERE se.aggregateId = :aggregateId AND se.sequenceNumber > :afterSequence ORDER BY se.sequenceNumber")
    List<StoredEvent> findEventsAfterSequence(String aggregateId, long afterSequence);
}
