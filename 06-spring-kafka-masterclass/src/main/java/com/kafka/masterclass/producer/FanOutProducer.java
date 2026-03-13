package com.kafka.masterclass.producer;

import com.kafka.masterclass.model.NotificationEvent;
import com.kafka.masterclass.model.NotificationType;
import com.kafka.masterclass.model.OrderEvent;
import com.kafka.masterclass.model.PaymentEvent;
import com.kafka.masterclass.model.PaymentStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Fan-Out Producer — Concept: Multi-Topic Fan-Out
 *
 * A single inbound OrderEvent triggers writes to MULTIPLE topics.
 * Different consumer groups independently process each topic:
 *   - orders        → inventory service (reduces stock)
 *   - payments      → payment processor
 *   - notifications → email/SMS service
 *   - audit         → compliance log
 *
 * This pattern decouples services while keeping event ordering
 * within each topic's partition.
 */
@Component
public class FanOutProducer {

    private static final Logger log = LoggerFactory.getLogger(FanOutProducer.class);

    private final KafkaTemplate<String, Object> transactionalKafkaTemplate;

    @Value("${app.kafka.topics.orders}")
    private String ordersTopic;
    @Value("${app.kafka.topics.payments}")
    private String paymentsTopic;
    @Value("${app.kafka.topics.notifications}")
    private String notificationsTopic;
    @Value("${app.kafka.topics.audit}")
    private String auditTopic;
    @Value("${app.kafka.topics.inventory}")
    private String inventoryTopic;

    public FanOutProducer(
            @Qualifier("transactionalKafkaTemplate") KafkaTemplate<String, Object> template) {
        this.transactionalKafkaTemplate = template;
    }

    /**
     * Fan-out a single order across 5 topics atomically.
     * All writes are in one Kafka transaction — all or nothing.
     */
    public void fanOut(OrderEvent order) {
        transactionalKafkaTemplate.executeInTransaction(ops -> {
            String correlationId = order.getCorrelationId() != null
                    ? order.getCorrelationId() : UUID.randomUUID().toString();

            // 1) Main order topic
            ops.send(ordersTopic, order.getOrderId(), order);

            // 2) Payment initiation
            PaymentEvent payment = PaymentEvent.builder()
                    .paymentId(UUID.randomUUID().toString())
                    .orderId(order.getOrderId())
                    .customerId(order.getCustomerId())
                    .amount(order.getPrice() * order.getQuantity())
                    .currency("USD")
                    .status(PaymentStatus.INITIATED)
                    .provider("STRIPE")
                    .build();
            ops.send(paymentsTopic, order.getOrderId(), payment);

            // 3) Notification
            NotificationEvent notification = NotificationEvent.builder()
                    .notificationId(UUID.randomUUID().toString())
                    .userId(order.getCustomerId())
                    .type(NotificationType.EMAIL)
                    .subject("Order Received: " + order.getOrderId())
                    .body("We received your order. Total: $"
                            + (order.getPrice() * order.getQuantity()))
                    .referenceId(order.getOrderId())
                    .build();
            ops.send(notificationsTopic, order.getCustomerId(), notification);

            // 4) Inventory reservation
            String inventoryMsg = String.format(
                    "{\"action\":\"RESERVE\",\"productId\":\"%s\",\"qty\":%d,\"orderId\":\"%s\"}",
                    order.getProductId(), order.getQuantity(), order.getOrderId());
            ops.send(inventoryTopic, order.getProductId(), inventoryMsg);

            // 5) Audit log
            String auditMsg = String.format(
                    "{\"event\":\"ORDER_FAN_OUT\",\"orderId\":\"%s\",\"correlationId\":\"%s\"}",
                    order.getOrderId(), correlationId);
            ops.send(auditTopic, order.getOrderId(), auditMsg);

            log.info("[FAN-OUT] Order [{}] fanned out to 5 topics", order.getOrderId());
            return true;
        });
    }
}
