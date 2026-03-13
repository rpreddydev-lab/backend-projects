package com.cloud.masterclass.outbox;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repository for the transactional outbox table.
 *
 * <p>The relay query fetches up to 50 PENDING events ordered by creation time,
 * which gives us a natural FIFO delivery order per aggregate.
 */
@Repository
public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {

    /**
     * Fetch next batch of unpublished events.
     * Ordered by createdAt so events are published in the order they were written.
     * LIMIT 50 prevents the relay from loading too much into memory at once.
     */
    @Query("SELECT o FROM OutboxEvent o WHERE o.status = 'PENDING' ORDER BY o.createdAt ASC LIMIT 50")
    List<OutboxEvent> findPendingEvents();

    /**
     * Count events by status — used for metrics and monitoring.
     */
    long countByStatus(OutboxEvent.Status status);
}
