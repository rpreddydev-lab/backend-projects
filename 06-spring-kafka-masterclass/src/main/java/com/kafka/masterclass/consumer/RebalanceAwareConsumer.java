package com.kafka.masterclass.consumer;

import com.kafka.masterclass.model.OrderEvent;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.TopicPartition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.listener.ConsumerSeekAware;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Map;

/**
 * Rebalance-Aware Consumer — Concepts:
 *
 *  1. Consumer Rebalance
 *     A rebalance is triggered when:
 *      - A new consumer joins the group
 *      - An existing consumer leaves or crashes (session.timeout.ms exceeded)
 *      - The topic's partition count changes
 *      - The group coordinator detects a slow consumer (max.poll.interval.ms)
 *
 *     During rebalance: ALL consumption pauses until every partition is
 *     reassigned. This is a "stop-the-world" event for the group.
 *
 *  2. Partition Assignment Strategies
 *      RangeAssignor    — assigns contiguous partitions per consumer
 *      RoundRobinAssignor — distributes evenly in round-robin order
 *      StickyAssignor   — minimizes partition movements on rebalance
 *      CooperativeStickyAssignor — incremental rebalance (no stop-the-world)
 *
 *  3. ConsumerSeekAware
 *     Allows seeking to specific offsets after partition assignment.
 *     Use cases: reprocessing, time-based replay, offset reset.
 *
 *  4. onPartitionsAssigned / onPartitionsRevoked
 *     Called before/after each rebalance. Used to:
 *      - Flush in-flight state before revocation
 *      - Initialize state after assignment
 *      - Seek to custom offsets
 */
@Component
public class RebalanceAwareConsumer implements ConsumerSeekAware {

    private static final Logger log = LoggerFactory.getLogger(RebalanceAwareConsumer.class);

    // Holds the seek callback for custom offset management
    private ConsumerSeekCallback seekCallback;

    @KafkaListener(
            topics           = "${app.kafka.topics.payments}",
            groupId          = "payment-rebalance-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void consumePayment(ConsumerRecord<String, Object> record,
                               Acknowledgment acknowledgment) {
        log.debug("[REBALANCE-CONSUMER] Payment key={} partition={} offset={}",
                record.key(), record.partition(), record.offset());
        acknowledgment.acknowledge();
    }

    // ── ConsumerSeekAware callbacks ───────────────────────────────────────────

    @Override
    public void registerSeekCallback(ConsumerSeekCallback callback) {
        // Store callback for use in onPartitionsAssigned
        this.seekCallback = callback;
    }

    @Override
    public void onPartitionsAssigned(Map<TopicPartition, Long> assignments,
                                     ConsumerSeekCallback callback) {
        log.info("[REBALANCE] Partitions ASSIGNED: {}",
                assignments.keySet().stream()
                        .map(tp -> tp.topic() + "-" + tp.partition())
                        .toList());

        // Example: seek to beginning for a specific partition on assignment
        // Useful for reprocessing after deployment
        // assignments.forEach((tp, offset) -> {
        //     if (tp.partition() == 0) callback.seekToBeginning(tp.topic(), tp.partition());
        // });

        // Example: seek to a specific offset (e.g., resume from checkpoint)
        // callback.seek(tp.topic(), tp.partition(), checkpointOffset);
    }

    @Override
    public void onPartitionsRevoked(Collection<TopicPartition> partitions) {
        log.info("[REBALANCE] Partitions REVOKED: {}",
                partitions.stream()
                        .map(tp -> tp.topic() + "-" + tp.partition())
                        .toList());
        // Flush any in-memory state, commit transactional DB state, etc.
    }

    @Override
    public void onIdleContainer(Map<TopicPartition, Long> assignments,
                                ConsumerSeekCallback callback) {
        // Called when no messages received for idleEventInterval
        // Useful for health monitoring or time-triggered processing
        log.debug("[REBALANCE] Consumer idle — no messages received recently");
    }

    /**
     * Programmatically seek to beginning — e.g., triggered by admin API
     * to replay all messages for a partition.
     */
    public void seekToBeginning(String topic, int partition) {
        if (seekCallback != null) {
            seekCallback.seekToBeginning(topic, partition);
            log.info("[REBALANCE] Seeked to beginning: {}-{}", topic, partition);
        }
    }

    /**
     * Seek to a specific offset — e.g., for surgical reprocessing.
     */
    public void seekToOffset(String topic, int partition, long offset) {
        if (seekCallback != null) {
            seekCallback.seek(topic, partition, offset);
            log.info("[REBALANCE] Seeked to offset {} on {}-{}", offset, topic, partition);
        }
    }
}
