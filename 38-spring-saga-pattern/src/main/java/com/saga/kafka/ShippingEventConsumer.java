package com.saga.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.saga.event.InventoryResultEvent;
import com.saga.event.ShippingResultEvent;
import com.saga.service.IdempotencyService;
import com.saga.service.OrderSagaOrchestrator;
import com.saga.service.ShippingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Listens to {@code inventory-result}, ships the order on success,
 * and notifies the orchestrator with the shipping outcome.
 */
@Component
public class ShippingEventConsumer {

    private static final Logger log   = LoggerFactory.getLogger(ShippingEventConsumer.class);
    private static final String GROUP = "shipping-service";

    private final ObjectMapper           objectMapper;
    private final ShippingService        shippingService;
    private final OrderSagaOrchestrator  orchestrator;
    private final IdempotencyService     idempotencyService;

    public ShippingEventConsumer(ObjectMapper objectMapper,
                                  ShippingService shippingService,
                                  OrderSagaOrchestrator orchestrator,
                                  IdempotencyService idempotencyService) {
        this.objectMapper       = objectMapper;
        this.shippingService    = shippingService;
        this.orchestrator       = orchestrator;
        this.idempotencyService = idempotencyService;
    }

    @KafkaListener(topics = "inventory-result", groupId = GROUP,
                   containerFactory = "kafkaListenerContainerFactory")
    public void handle(String message) {
        try {
            InventoryResultEvent event = objectMapper.readValue(message, InventoryResultEvent.class);
            log.info("ShippingEventConsumer received inventory result for order {}", event.getOrderId());
            if (!event.isSuccess()) {
                log.info("Inventory failed for order {} — skipping shipping step", event.getOrderId());
                return;
            }
            if (idempotencyService.isAlreadyProcessed(event.getEventId(), GROUP)) {
                log.warn("Duplicate inventory-result event {} ignored", event.getEventId());
                return;
            }
            ShippingResultEvent result = shippingService.shipOrder(event);
            orchestrator.onShippingResult(result);
            idempotencyService.markProcessed(event.getEventId(), GROUP);
        } catch (Exception e) {
            log.error("Error processing inventory-result message: {}", e.getMessage(), e);
        }
    }
}
