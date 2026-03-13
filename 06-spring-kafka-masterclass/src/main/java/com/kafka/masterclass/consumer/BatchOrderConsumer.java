package com.kafka.masterclass.consumer;

import com.kafka.masterclass.model.OrderEvent;
import com.kafka.masterclass.service.OrderProcessingService;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Batch Consumer — Concept: Batch Message Processing
 *
 * Instead of processing one message at a time, the batch consumer receives
 * a List of all records polled in one poll() call (up to max.poll.records).
 *
 * Benefits:
 *  - Significantly higher throughput (one DB transaction for N records)
 *  - Reduced network round trips
 *  - Better CPU utilization (amortized deserialization)
 *
 * Trade-offs:
 *  - Larger memory footprint
 *  - An error in one record can affect the whole batch
 *  - Partial batch commits require careful offset management
 *
 * Offset handling in batch mode:
 *  - acknowledgment.acknowledge() commits offsets for ALL records in the batch
 *  - For partial commits use acknowledgment.nack(index, sleepDuration)
 *    which seeks back to the failed record's position
 */
@Component
public class BatchOrderConsumer {

    private static final Logger log = LoggerFactory.getLogger(BatchOrderConsumer.class);

    private final OrderProcessingService orderProcessingService;

    public BatchOrderConsumer(OrderProcessingService orderProcessingService) {
        this.orderProcessingService = orderProcessingService;
    }

    @KafkaListener(
            topics           = "${app.kafka.topics.orders}",
            groupId          = "order-batch-processor-group",
            containerFactory = "batchKafkaListenerContainerFactory"
    )
    public void consumeBatch(List<ConsumerRecord<String, Object>> records,
                             Acknowledgment acknowledgment) {

        log.info("[BATCH] Received batch of {} orders", records.size());
        long start = System.currentTimeMillis();

        int processed = 0;
        for (ConsumerRecord<String, Object> record : records) {
            try {
                if (record.value() instanceof OrderEvent order) {
                    orderProcessingService.process(order);
                    processed++;
                }
            } catch (Exception e) {
                log.error("[BATCH] Failed to process record at offset {}: {}",
                        record.offset(), e.getMessage());
                // In a real scenario: collect failed records, send to DLQ,
                // then commit the rest. Here we log and continue.
            }
        }

        // Commit offsets for the entire batch atomically
        acknowledgment.acknowledge();

        log.info("[BATCH] Batch complete: {}/{} processed in {}ms",
                processed, records.size(), System.currentTimeMillis() - start);
    }

    /**
     * Demonstrates typed List<T> injection — Spring deserializes each record
     * to OrderEvent directly when the listener container factory is configured
     * with a typed consumer factory. Here we show the raw List<OrderEvent> form.
     */
    @KafkaListener(
            topics           = "${app.kafka.topics.notifications}",
            groupId          = "notification-batch-group",
            containerFactory = "batchKafkaListenerContainerFactory"
    )
    public void consumeNotificationBatch(List<ConsumerRecord<String, Object>> records,
                                         Acknowledgment acknowledgment) {
        log.info("[BATCH-NOTIFY] Processing {} notification records", records.size());
        // Process all notifications — e.g., bulk email dispatch
        records.forEach(r -> log.debug("  notification key={} offset={}", r.key(), r.offset()));
        acknowledgment.acknowledge();
    }
}
