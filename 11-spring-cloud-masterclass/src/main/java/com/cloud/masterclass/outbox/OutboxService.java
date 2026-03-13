package com.cloud.masterclass.outbox;

import com.cloud.masterclass.config.KafkaConfig;
import com.cloud.masterclass.event.OrderEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Outbox Service — writes events to the outbox table within the caller's transaction.
 *
 * <p>Call this INSIDE a {@code @Transactional} method alongside your entity save.
 * The event and the entity will be committed atomically.
 *
 * <p>Usage in OrderService:
 * <pre>
 *   Order saved = orderRepository.save(order);        // persists order
 *   outboxService.saveEvent(buildOrderEvent(saved));  // persists outbox row
 *   // Both committed together — guaranteed consistency
 * </pre>
 */
@Service
public class OutboxService {

    private static final Logger log = LoggerFactory.getLogger(OutboxService.class);

    private final OutboxEventRepository outboxRepository;
    private final ObjectMapper objectMapper;

    public OutboxService(OutboxEventRepository outboxRepository, ObjectMapper objectMapper) {
        this.outboxRepository = outboxRepository;
        this.objectMapper     = objectMapper;
    }

    /**
     * Persist an OrderEvent to the outbox table.
     * Must be called within a transaction (the caller's @Transactional boundary).
     *
     * @param orderEvent the event to enqueue
     * @return the saved OutboxEvent (useful for tests)
     */
    public OutboxEvent saveEvent(OrderEvent orderEvent) {
        try {
            String payload = objectMapper.writeValueAsString(orderEvent);
            OutboxEvent outboxEvent = OutboxEvent.builder()
                    .eventId(orderEvent.getEventId())
                    .aggregateType("Order")
                    .aggregateId(orderEvent.getOrderReference())
                    .eventType(orderEvent.getEventType())
                    .payload(payload)
                    .topic(KafkaConfig.ORDERS_TOPIC)
                    .build();

            OutboxEvent saved = outboxRepository.save(outboxEvent);
            log.debug("Outbox event saved: eventId={} type={} orderRef={}",
                    orderEvent.getEventId(), orderEvent.getEventType(), orderEvent.getOrderReference());
            return saved;

        } catch (JsonProcessingException e) {
            // This should never happen for a well-formed OrderEvent — fail fast
            throw new RuntimeException("Failed to serialize OrderEvent for outbox", e);
        }
    }
}
