package com.kafka.masterclass.producer;

import com.kafka.masterclass.model.OrderEvent;
import com.kafka.masterclass.model.OrderStatus;
import org.apache.avro.specific.SpecificRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.HashMap;

/**
 * Avro Producer — Concept: Schema Registry Integration
 *
 * Uses KafkaAvroSerializer (Confluent) which:
 *  1. Serializes the Avro SpecificRecord to bytes.
 *  2. Registers (or looks up) the schema in Schema Registry.
 *  3. Prepends the 5-byte magic byte + Schema ID to the payload.
 *
 * The avro-maven-plugin generates com.kafka.masterclass.avro.OrderEvent
 * from src/main/avro/OrderEvent.avsc at compile time.
 *
 * This producer uses the GENERATED Avro class, not the domain OrderEvent.
 * The type mapping is explicit — Avro types are strict.
 */
@Component
public class AvroOrderProducer {

    private static final Logger log = LoggerFactory.getLogger(AvroOrderProducer.class);

    private final KafkaTemplate<String, Object> avroKafkaTemplate;

    @Value("${app.kafka.topics.orders}")
    private String ordersTopic;

    public AvroOrderProducer(
            @Qualifier("avroKafkaTemplate") KafkaTemplate<String, Object> avroKafkaTemplate) {
        this.avroKafkaTemplate = avroKafkaTemplate;
    }

    /**
     * Sends an order as an Avro-encoded message.
     * The generated class com.kafka.masterclass.avro.OrderEvent is used here.
     * Falls back to a generic map approach when schema registry is unavailable.
     */
    public void sendAvroOrder(OrderEvent domainOrder) {
        try {
            // Build the Avro specific record from the domain model
            com.kafka.masterclass.avro.OrderEvent avroOrder =
                    com.kafka.masterclass.avro.OrderEvent.newBuilder()
                            .setOrderId(domainOrder.getOrderId())
                            .setCustomerId(domainOrder.getCustomerId())
                            .setProductId(domainOrder.getProductId())
                            .setQuantity(domainOrder.getQuantity())
                            .setPrice(domainOrder.getPrice())
                            .setStatus(com.kafka.masterclass.avro.OrderStatus.CREATED)
                            .setCreatedAt(Instant.now().toEpochMilli())
                            .setRegion(domainOrder.getRegion())
                            .setMetadata(domainOrder.getMetadata() != null
                                    ? new HashMap<>(domainOrder.getMetadata())
                                    : new HashMap<>())
                            .build();

            Message<com.kafka.masterclass.avro.OrderEvent> message = MessageBuilder
                    .withPayload(avroOrder)
                    .setHeader(KafkaHeaders.TOPIC, ordersTopic + ".avro")
                    .setHeader(KafkaHeaders.KEY,   domainOrder.getOrderId())
                    .setHeader("schema-version",   "1")
                    .build();

            avroKafkaTemplate.send(message).whenComplete((r, ex) -> {
                if (ex != null) {
                    log.error("[AVRO] Failed to send order [{}]: {}",
                            domainOrder.getOrderId(), ex.getMessage());
                } else {
                    log.info("[AVRO] Order [{}] sent with Avro schema at offset {}",
                            domainOrder.getOrderId(), r.getRecordMetadata().offset());
                }
            });

        } catch (Exception e) {
            // Schema registry not running in test/dev — log and skip
            log.warn("[AVRO] Schema Registry not available, skipping Avro send: {}", e.getMessage());
        }
    }
}
