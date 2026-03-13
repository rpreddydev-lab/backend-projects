package com.outbox.service;

import com.outbox.domain.OutboxEvent;
import com.outbox.domain.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Outbox event poller — the relay process of the Outbox Pattern.
 *
 * <p>Periodically polls the {@code outbox_events} table for unprocessed events,
 * "publishes" them to the message broker (simulated here by logging), then marks
 * them as processed. In production this would use a KafkaTemplate or MessageChannel.</p>
 *
 * <p>A real implementation might use Debezium CDC instead of polling, but scheduled
 * polling is simpler and works well for moderate throughput.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OutboxEventPoller {

    private final OutboxEventRepository outboxEventRepository;

    /**
     * Polls every 5 seconds for unprocessed outbox events.
     * Uses a fixed delay (not fixed rate) to prevent overlapping executions.
     */
    @Scheduled(fixedDelay = 5000)
    @Transactional
    public void pollAndPublish() {
        // Batch-limited fetch: prevents OOM on large backlogs; process up to 100 events per cycle.
        List<OutboxEvent> pending = outboxEventRepository.findTop100ByProcessedFalseOrderByCreatedAtAsc();

        if (pending.isEmpty()) {
            log.debug("Outbox poller: no pending events");
            return;
        }

        log.info("Outbox poller: publishing {} events (batch capped at 100)", pending.size());
        for (OutboxEvent event : pending) {
            try {
                publish(event);
                event.setProcessed(true);
                event.setProcessedAt(LocalDateTime.now());
                log.info("Published outbox event id={} type={} aggregateId={}",
                        event.getId(), event.getEventType(), event.getAggregateId());
            } catch (Exception ex) {
                int newRetryCount = event.getRetryCount() + 1;
                event.setRetryCount(newRetryCount);
                if (newRetryCount >= OutboxEvent.MAX_RETRIES) {
                    log.error("Outbox event id={} exceeded max retries ({}) — marking as dead-letter",
                            event.getId(), OutboxEvent.MAX_RETRIES, ex);
                } else {
                    log.warn("Failed to publish outbox event id={}, retry {}/{}",
                            event.getId(), newRetryCount, OutboxEvent.MAX_RETRIES, ex);
                }
            }
            outboxEventRepository.save(event);
        }
    }

    /**
     * Simulate publishing to Kafka.
     * In production: kafkaTemplate.send("orders-topic", event.getAggregateId(), event.getPayload())
     */
    private void publish(OutboxEvent event) {
        log.debug("→ [Kafka/MQ] topic=orders aggregate={} type={} payload={}",
                event.getAggregateType(), event.getEventType(), event.getPayload());
    }
}
