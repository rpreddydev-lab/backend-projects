package com.events.outbox;

import com.events.model.OutboxEvent;
import com.events.repository.OutboxEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * OutboxRelay — polls the outbox_events table and "publishes" unpublished events.
 *
 * This is the relay/forwarder component of the Transactional Outbox Pattern:
 *
 *   [Business TX] ──saves──► [orders table]
 *                 └─saves──► [outbox_events table]  ← same atomic transaction
 *
 *   [OutboxRelay] ─polls──► [outbox_events WHERE published=false]
 *                 └─sends──► Kafka / RabbitMQ / HTTP webhook
 *                 └─marks──► published=true
 *
 * Benefits:
 * - No message lost: if the broker is unavailable, the relay retries on next poll
 * - Exactly-once within DB: same tx as the business write
 * - At-least-once to broker: relay uses idempotent producer / deduplication
 *
 * In this demo the "publish" step just logs the event.
 * In production replace the log statement with a Kafka producer call.
 */
@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxEventRepository outboxEventRepository;

    public OutboxRelay(OutboxEventRepository outboxEventRepository) {
        this.outboxEventRepository = outboxEventRepository;
    }

    /**
     * Runs every 5 seconds.
     * Each invocation opens its own transaction, so failures are isolated.
     */
    @Scheduled(fixedDelay = 5000)
    @Transactional
    public void relay() {
        List<OutboxEvent> pending = outboxEventRepository.findByPublishedFalseOrderByCreatedAtAsc();

        if (pending.isEmpty()) return;

        log.info("[OUTBOX] Relaying {} pending event(s)", pending.size());

        for (OutboxEvent evt : pending) {
            try {
                // ─── In production: kafkaTemplate.send("orders-topic", evt.getPayload()) ───
                log.info("[OUTBOX] Publishing {} for {}#{}: {}",
                        evt.getEventType(), evt.getAggregateType(),
                        evt.getAggregateId(), evt.getPayload());

                evt.markPublished();
                outboxEventRepository.save(evt);

            } catch (Exception e) {
                log.error("[OUTBOX] Failed to publish event #{}: {}", evt.getId(), e.getMessage());
                // Do NOT mark as published — will be retried on next poll
            }
        }
    }
}
