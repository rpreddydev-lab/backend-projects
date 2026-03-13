package com.kafka.masterclass.producer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/**
 * Compacted Topic Producer — Concept: Log Compaction & Tombstone Records
 *
 * Log Compaction:
 *  - Kafka retains only the LATEST record for each unique key in a compacted topic.
 *  - Older records with the same key are eventually garbage collected.
 *  - Use case: maintaining the latest state of an entity (user profile, product price).
 *
 * Tombstone Record:
 *  - A record with the key set and a NULL value.
 *  - Instructs Kafka's log cleaner to DELETE all records for that key.
 *  - Use case: GDPR deletion, account closure.
 *
 * Topic config: cleanup.policy=compact (set in KafkaTopicConfig for user-events).
 */
@Component
public class CompactedTopicProducer {

    private static final Logger log = LoggerFactory.getLogger(CompactedTopicProducer.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Value("${app.kafka.topics.user-events}")
    private String userEventsTopic;

    public CompactedTopicProducer(
            @Qualifier("kafkaTemplate") KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    /**
     * Upsert user state — only the latest record per userId is kept
     * after log compaction runs.
     */
    public void upsertUser(String userId, Object userState) {
        kafkaTemplate.send(userEventsTopic, userId, userState)
                .whenComplete((r, ex) -> {
                    if (ex == null) {
                        log.info("[COMPACT] Upserted user [{}] at offset {}",
                                userId, r.getRecordMetadata().offset());
                    }
                });
    }

    /**
     * Publishes a tombstone (null value) to delete the user key from the
     * compacted topic. After the log cleaner runs, no record for this userId
     * will remain.
     *
     * IMPORTANT: Must use kafkaTemplate.send(topic, key, null) — not a
     * serialized "null" string, but a genuinely null payload.
     */
    public void deleteUser(String userId) {
        kafkaTemplate.send(userEventsTopic, userId, null)
                .whenComplete((r, ex) -> {
                    if (ex == null) {
                        log.info("[COMPACT] Tombstone published for user [{}] — key will be deleted",
                                userId);
                    }
                });
    }
}
