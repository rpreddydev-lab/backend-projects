package com.outbox.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {
    /** Unbounded — use only in tests or admin queries. */
    List<OutboxEvent> findByProcessedFalseOrderByCreatedAtAsc();
    /** Batched fetch for the poller — prevents OOM on large backlogs. */
    List<OutboxEvent> findTop100ByProcessedFalseOrderByCreatedAtAsc();
    long countByProcessedFalse();
}
