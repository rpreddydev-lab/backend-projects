package com.saga.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.saga.event.InventoryResultEvent;
import com.saga.event.PaymentResultEvent;
import com.saga.model.Order;
import com.saga.repository.OrderRepository;
import com.saga.service.IdempotencyService;
import com.saga.service.InventoryService;
import com.saga.service.OrderSagaOrchestrator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/**
 * Listens to {@code payment-result}, reserves inventory on success,
 * then publishes the result to {@code inventory-result}.
 */
@Component
public class InventoryEventConsumer {

    private static final Logger log   = LoggerFactory.getLogger(InventoryEventConsumer.class);
    private static final String GROUP = "inventory-service";

    private final ObjectMapper           objectMapper;
    private final InventoryService       inventoryService;
    private final OrderSagaOrchestrator  orchestrator;
    private final IdempotencyService     idempotencyService;
    private final OrderRepository        orderRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;

    public InventoryEventConsumer(ObjectMapper objectMapper,
                                   InventoryService inventoryService,
                                   OrderSagaOrchestrator orchestrator,
                                   IdempotencyService idempotencyService,
                                   OrderRepository orderRepository,
                                   KafkaTemplate<String, String> kafkaTemplate) {
        this.objectMapper       = objectMapper;
        this.inventoryService   = inventoryService;
        this.orchestrator       = orchestrator;
        this.idempotencyService = idempotencyService;
        this.orderRepository    = orderRepository;
        this.kafkaTemplate      = kafkaTemplate;
    }

    @KafkaListener(topics = "payment-result", groupId = GROUP,
                   containerFactory = "kafkaListenerContainerFactory")
    public void handle(String message) {
        try {
            PaymentResultEvent event = objectMapper.readValue(message, PaymentResultEvent.class);
            log.info("InventoryEventConsumer received payment result for order {}", event.getOrderId());
            if (!event.isSuccess()) {
                log.info("Payment failed for order {} — skipping inventory step", event.getOrderId());
                return;
            }
            if (idempotencyService.isAlreadyProcessed(event.getEventId(), GROUP)) {
                log.warn("Duplicate payment-result event {} ignored", event.getEventId());
                return;
            }
            // Retrieve quantity from the persisted order
            Order order = orderRepository.findById(event.getOrderId()).orElse(null);
            int quantity = order != null ? order.getQuantity() : 0;

            InventoryResultEvent result = inventoryService.reserveInventory(event, quantity);
            orchestrator.onInventoryResult(result);
            String json = objectMapper.writeValueAsString(result);
            kafkaTemplate.send("inventory-result", event.getOrderId(), json);
            idempotencyService.markProcessed(event.getEventId(), GROUP);
        } catch (Exception e) {
            log.error("Error processing payment-result message: {}", e.getMessage(), e);
        }
    }
}
