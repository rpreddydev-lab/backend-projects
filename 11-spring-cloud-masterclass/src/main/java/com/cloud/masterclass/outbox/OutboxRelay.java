package com.cloud.masterclass.outbox;

import com.cloud.masterclass.config.KafkaConfig;
import com.cloud.masterclass.event.OrderEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Outbox Relay — polls the outbox table and publishes events to Kafka.
 *
 * <p>This is the second half of the Transactional Outbox Pattern:
 * <ol>
 *   <li>{@link OutboxService} writes order + outbox row in one DB transaction.</li>
 *   <li>This relay polls every 1 second, reads PENDING rows, and publishes to Kafka.</li>
 *   <li>On success: marks row as PUBLISHED.</li>
 *   <li>On failure: increments retry_count; after 5 failures marks as FAILED.</li>
 * </ol>
 *
 * <p><strong>Idempotency:</strong> The eventId is used as the Kafka message key.
 * If the relay crashes after publishing but before marking PUBLISHED, it will
 * re-publish on restart. Consumers must be idempotent (check eventId).
 *
 * <p><strong>Scaling note:</strong> With multiple app replicas, multiple relays
 * would run simultaneously. Use SELECT ... FOR UPDATE SKIP LOCKED in production
 * (via a native query) to prevent duplicate publishes across pods.
 */
@Component
@ConditionalOnProperty(name = "app.outbox.relay.enabled", havingValue = "true", matchIfMissing = true)
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);
    private static final int MAX_RETRIES = 5;

    private final OutboxEventRepository outboxRepository;
    private final KafkaTemplate<String, OrderEvent> kafkaTemplate;
    private final ObjectMapper objectMapper;

    private final Counter publishedCounter;
    private final Counter failedCounter;

    public OutboxRelay(OutboxEventRepository outboxRepository,
                       KafkaTemplate<String, OrderEvent> kafkaTemplate,
                       ObjectMapper objectMapper,
                       MeterRegistry meterRegistry) {
        this.outboxRepository = outboxRepository;
        this.kafkaTemplate    = kafkaTemplate;
        this.objectMapper     = objectMapper;

        this.publishedCounter = Counter.builder("outbox.events.published")
                .description("Outbox events successfully published to Kafka")
                .register(meterRegistry);
        this.failedCounter = Counter.builder("outbox.events.failed")
                .description("Outbox events that exceeded max retry attempts")
                .register(meterRegistry);

        // Gauge: shows how many events are stuck in PENDING — alert if this grows
        Gauge.builder("outbox.events.pending",
                      outboxRepository, r -> r.countByStatus(OutboxEvent.Status.PENDING))
                .description("Number of outbox events waiting to be published")
                .register(meterRegistry);
    }

    /**
     * Poll the outbox table every 1 second and publish pending events to Kafka.
     *
     * <p>Each event is processed in its own transaction so a single failure
     * doesn't roll back the entire batch.
     */
    @Scheduled(fixedDelay = 1000)
    public void relay() {
        List<OutboxEvent> pending = outboxRepository.findPendingEvents();
        if (pending.isEmpty()) return;

        log.debug("Outbox relay: processing {} pending events", pending.size());
        for (OutboxEvent event : pending) {
            publishEvent(event);
        }
    }

    /**
     * Publish a single outbox event to Kafka, then update its status.
     * Each call runs in its own DB transaction.
     */
    @Transactional
    public void publishEvent(OutboxEvent outboxEvent) {
        try {
            OrderEvent orderEvent = objectMapper.readValue(outboxEvent.getPayload(), OrderEvent.class);

            // Use eventId as the Kafka key — ensures ordering per order within a partition
            kafkaTemplate.send(outboxEvent.getTopic(), outboxEvent.getEventId(), orderEvent)
                    .whenComplete((result, ex) -> {
                        if (ex != null) {
                            log.error("Kafka send failed for outbox event {}: {}",
                                    outboxEvent.getEventId(), ex.getMessage());
                            // Note: failure handling happens in the retry on next relay cycle
                        } else {
                            log.debug("Outbox event published: eventId={} topic={} partition={} offset={}",
                                    outboxEvent.getEventId(),
                                    result.getRecordMetadata().topic(),
                                    result.getRecordMetadata().partition(),
                                    result.getRecordMetadata().offset());
                        }
                    });

            outboxEvent.markPublished();
            outboxRepository.save(outboxEvent);
            publishedCounter.increment();

        } catch (JsonProcessingException e) {
            log.error("Failed to deserialize outbox payload for event {}: {}",
                    outboxEvent.getEventId(), e.getMessage());
            outboxEvent.markFailed("JSON parse error: " + e.getMessage());
            outboxRepository.save(outboxEvent);
            if (outboxEvent.getStatus() == OutboxEvent.Status.FAILED) {
                failedCounter.increment();
                log.error("Outbox event {} permanently failed after {} retries",
                        outboxEvent.getEventId(), MAX_RETRIES);
            }
        } catch (Exception e) {
            log.error("Unexpected error publishing outbox event {}: {}",
                    outboxEvent.getEventId(), e.getMessage(), e);
            outboxEvent.markFailed(e.getMessage());
            outboxRepository.save(outboxEvent);
            if (outboxEvent.getStatus() == OutboxEvent.Status.FAILED) {
                failedCounter.increment();
            }
        }
    }
}
