package com.eventsourcing.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface AccountEventRepository extends JpaRepository<AccountEvent, Long> {

    /** All events for an aggregate in order. */
    List<AccountEvent> findByAggregateIdOrderBySequenceNoAsc(String aggregateId);

    /** Next sequence number = max + 1 (or 1 if none). */
    @Query("SELECT COALESCE(MAX(e.sequenceNo), 0) FROM AccountEvent e WHERE e.aggregateId = :aggregateId")
    long findMaxSequenceNo(String aggregateId);

    /** Check if aggregate exists at all. */
    boolean existsByAggregateId(String aggregateId);
}
