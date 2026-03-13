package com.kafka.masterclass.producer;

import com.kafka.masterclass.model.NotificationEvent;
import com.kafka.masterclass.model.NotificationType;
import com.kafka.masterclass.model.OrderEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Transactional Producer — Concept: Exactly-Once Semantics (EOS)
 *
 *  Problem: Without transactions, a producer can partially publish to multiple
 *  topics. If it crashes after writing to 'orders' but before 'notifications',
 *  the notification is lost and the system is inconsistent.
 *
 *  Solution: Kafka transactions guarantee that a set of sends either ALL commit
 *  or ALL abort, across any number of partitions/topics.
 *
 *  How it works:
 *   1. Producer calls beginTransaction()
 *   2. Sends N records to N topics/partitions
 *   3. commitTransaction() → broker writes a "commit marker" to each partition
 *   4. Consumers with isolation.level=read_committed only see committed data
 *
 *  Spring Integration:
 *   @Transactional on the method — Spring wraps it in begin/commit/rollback.
 *   KafkaTransactionManager is registered as the transaction manager.
 *
 *  Exactly-Once Semantics (EOS) requires:
 *   - enable.idempotence=true
 *   - transactional.id set (unique per producer instance)
 *   - acks=all
 *   - Consumer isolation.level=read_committed
 */
@Component
public class TransactionalOrderProducer {

    private static final Logger log = LoggerFactory.getLogger(TransactionalOrderProducer.class);

    private final KafkaTemplate<String, Object> transactionalKafkaTemplate;

    @Value("${app.kafka.topics.orders}")
    private String ordersTopic;

    @Value("${app.kafka.topics.notifications}")
    private String notificationsTopic;

    @Value("${app.kafka.topics.audit}")
    private String auditTopic;

    public TransactionalOrderProducer(
            @Qualifier("transactionalKafkaTemplate") KafkaTemplate<String, Object> template) {
        this.transactionalKafkaTemplate = template;
    }

    /**
     * Publishes an OrderEvent AND a NotificationEvent atomically.
     * If the notification send fails, the order send is also rolled back.
     * Consumers will not see either record.
     *
     * Uses executeInTransaction() for programmatic transaction control,
     * which is more explicit than @Transactional for Kafka-only transactions.
     */
    public void publishOrderWithNotification(OrderEvent order, String userId) {
        transactionalKafkaTemplate.executeInTransaction(ops -> {
            // ① Send the order event
            ops.send(ordersTopic, order.getOrderId(), order);
            log.info("[TX] Sent order [{}] to topic '{}'", order.getOrderId(), ordersTopic);

            // ② Send the notification in the same transaction
            NotificationEvent notification = NotificationEvent.builder()
                    .notificationId(UUID.randomUUID().toString())
                    .userId(userId)
                    .type(NotificationType.EMAIL)
                    .subject("Order Confirmation: " + order.getOrderId())
                    .body("Your order for " + order.getProductId() + " has been placed.")
                    .referenceId(order.getOrderId())
                    .build();

            ops.send(notificationsTopic, userId, notification);
            log.info("[TX] Sent notification for order [{}] to topic '{}'",
                    order.getOrderId(), notificationsTopic);

            // ③ Send an audit record
            String auditPayload = String.format(
                    "{\"action\":\"ORDER_CREATED\",\"orderId\":\"%s\",\"userId\":\"%s\"}",
                    order.getOrderId(), userId);
            ops.send(auditTopic, order.getOrderId(), auditPayload);

            return true; // transaction commits
        });
        log.info("[TX] Transaction committed for order [{}]", order.getOrderId());
    }

    /**
     * Demonstrates @Transactional annotation approach.
     * Spring's AOP proxy intercepts this method and calls
     * KafkaTransactionManager.getTransaction() before the method body runs.
     */
    @Transactional("kafkaTransactionManager")
    public void publishOrderTransactional(OrderEvent order) {
        transactionalKafkaTemplate.send(ordersTopic, order.getOrderId(), order);

        // Simulated business logic — if it throws, Kafka sends are rolled back
        if ("INVALID_PRODUCT".equals(order.getProductId())) {
            throw new IllegalArgumentException("Product validation failed — rolling back TX");
        }

        transactionalKafkaTemplate.send(auditTopic, order.getOrderId(),
                "ORDER_CREATED:" + order.getOrderId());

        log.info("[TX @annotation] Published order [{}]", order.getOrderId());
    }
}
