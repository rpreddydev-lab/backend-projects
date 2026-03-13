package com.saga.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.saga.event.OrderCreatedEvent;
import com.saga.event.PaymentResultEvent;
import com.saga.service.IdempotencyService;
import com.saga.service.OrderSagaOrchestrator;
import com.saga.service.PaymentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/**
 * Listens to {@code order-created}, simulates payment, publishes the result
 * to {@code payment-result}, and notifies the orchestrator.
 */
@Component
public class PaymentEventConsumer {

    private static final Logger log   = LoggerFactory.getLogger(PaymentEventConsumer.class);
    private static final String GROUP = "payment-service";

    private final ObjectMapper           objectMapper;
    private final PaymentService         paymentService;
    private final OrderSagaOrchestrator  orchestrator;
    private final IdempotencyService     idempotencyService;
    private final KafkaTemplate<String, String> kafkaTemplate;

    public PaymentEventConsumer(ObjectMapper objectMapper,
                                 PaymentService paymentService,
                                 OrderSagaOrchestrator orchestrator,
                                 IdempotencyService idempotencyService,
                                 KafkaTemplate<String, String> kafkaTemplate) {
        this.objectMapper       = objectMapper;
        this.paymentService     = paymentService;
        this.orchestrator       = orchestrator;
        this.idempotencyService = idempotencyService;
        this.kafkaTemplate      = kafkaTemplate;
    }

    @KafkaListener(topics = "order-created", groupId = GROUP,
                   containerFactory = "kafkaListenerContainerFactory")
    public void handle(String message) {
        try {
            OrderCreatedEvent event = objectMapper.readValue(message, OrderCreatedEvent.class);
            log.info("PaymentEventConsumer received order {}", event.getOrderId());
            if (idempotencyService.isAlreadyProcessed(event.getEventId(), GROUP)) {
                log.warn("Duplicate order-created event {} ignored", event.getEventId());
                return;
            }
            PaymentResultEvent result = paymentService.processPayment(event);
            orchestrator.onPaymentResult(result);
            // Forward result so downstream consumers can pick it up
            String json = objectMapper.writeValueAsString(result);
            kafkaTemplate.send("payment-result", event.getOrderId(), json);
            idempotencyService.markProcessed(event.getEventId(), GROUP);
        } catch (Exception e) {
            log.error("Error processing order-created message: {}", e.getMessage(), e);
        }
    }
}
