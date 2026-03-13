package com.saga.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.saga.event.*;
import com.saga.model.*;
import com.saga.repository.OrderRepository;
import com.saga.repository.OutboxEventRepository;
import com.saga.repository.SagaLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Central saga orchestrator: drives the order through its state machine and
 * persists state-change + outbox entries atomically within each transaction.
 *
 * <pre>
 * STARTED
 *   -> PAYMENT_PENDING  (on startSaga)
 *   -> PAYMENT_SUCCESS  (on PaymentResultEvent success)
 *   -> PAYMENT_FAILED   (on PaymentResultEvent failure) -> COMPENSATING -> COMPENSATED
 *   -> INVENTORY_PENDING
 *   -> INVENTORY_SUCCESS
 *   -> INVENTORY_FAILED  -> COMPENSATING -> COMPENSATED
 *   -> SHIPPING_PENDING
 *   -> SHIPPING_SUCCESS  -> COMPLETED
 *   -> SHIPPING_FAILED   -> COMPENSATING -> COMPENSATED
 * </pre>
 */
@Service
public class OrderSagaOrchestrator {

    private static final Logger log = LoggerFactory.getLogger(OrderSagaOrchestrator.class);

    static final String TOPIC_ORDER_CREATED   = "order-created";
    static final String TOPIC_ORDER_CANCELLED = "order-cancelled";

    private final OrderRepository       orderRepository;
    private final SagaLogRepository     sagaLogRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper          objectMapper;

    public OrderSagaOrchestrator(OrderRepository orderRepository,
                                  SagaLogRepository sagaLogRepository,
                                  OutboxEventRepository outboxEventRepository,
                                  ObjectMapper objectMapper) {
        this.orderRepository       = orderRepository;
        this.sagaLogRepository     = sagaLogRepository;
        this.outboxEventRepository = outboxEventRepository;
        this.objectMapper          = objectMapper;
    }

    // -----------------------------------------------------------------------
    // Step 1 – Start saga (called from OrderController)
    // -----------------------------------------------------------------------

    @Transactional
    public Order startSaga(String customerId, String productId, int quantity, BigDecimal amount) {
        String correlationId = UUID.randomUUID().toString();
        Order order = new Order(customerId, productId, quantity, amount, correlationId);
        order = orderRepository.save(order);

        transition(order, SagaState.STARTED, SagaState.PAYMENT_PENDING, "startSaga", "Payment step queued");

        OrderCreatedEvent event = new OrderCreatedEvent(
                UUID.randomUUID().toString(), order.getId(), correlationId,
                customerId, productId, quantity, amount);
        saveOutboxEvent(order.getId(), "OrderCreatedEvent", TOPIC_ORDER_CREATED, event);
        log.info("Saga started for order {} correlationId={}", order.getId(), correlationId);
        return order;
    }

    // -----------------------------------------------------------------------
    // Step 2 – Payment result
    // -----------------------------------------------------------------------

    @Transactional
    public void onPaymentResult(PaymentResultEvent event) {
        Order order = findOrder(event.getOrderId());
        if (event.isSuccess()) {
            transition(order, SagaState.PAYMENT_PENDING, SagaState.PAYMENT_SUCCESS, "onPaymentResult",
                    "Payment txn=" + event.getTransactionId());
            transition(order, SagaState.PAYMENT_SUCCESS, SagaState.INVENTORY_PENDING, "onPaymentResult",
                    "Inventory step queued");
            // The inventory consumer will read the PaymentResultEvent from the topic directly;
            // we also save an outbox entry so the OutboxPublisher forwards it.
            // (The consumer reads from the Kafka topic published by the payment service.)
        } else {
            transition(order, SagaState.PAYMENT_PENDING, SagaState.PAYMENT_FAILED, "onPaymentResult",
                    "Payment failed: " + event.getFailureReason());
            compensate(order, event.getFailureReason());
        }
    }

    // -----------------------------------------------------------------------
    // Step 3 – Inventory result
    // -----------------------------------------------------------------------

    @Transactional
    public void onInventoryResult(InventoryResultEvent event) {
        Order order = findOrder(event.getOrderId());
        if (event.isSuccess()) {
            transition(order, SagaState.INVENTORY_PENDING, SagaState.INVENTORY_SUCCESS, "onInventoryResult",
                    "Reservation=" + event.getReservationId());
            transition(order, SagaState.INVENTORY_SUCCESS, SagaState.SHIPPING_PENDING, "onInventoryResult",
                    "Shipping step queued");
        } else {
            transition(order, SagaState.INVENTORY_PENDING, SagaState.INVENTORY_FAILED, "onInventoryResult",
                    "Inventory failed: " + event.getFailureReason());
            compensate(order, event.getFailureReason());
        }
    }

    // -----------------------------------------------------------------------
    // Step 4 – Shipping result
    // -----------------------------------------------------------------------

    @Transactional
    public void onShippingResult(ShippingResultEvent event) {
        Order order = findOrder(event.getOrderId());
        if (event.isSuccess()) {
            transition(order, SagaState.SHIPPING_PENDING, SagaState.SHIPPING_SUCCESS, "onShippingResult",
                    "Tracking=" + event.getTrackingId());
            transition(order, SagaState.SHIPPING_SUCCESS, SagaState.COMPLETED, "onShippingResult",
                    "Order completed");
        } else {
            transition(order, SagaState.SHIPPING_PENDING, SagaState.SHIPPING_FAILED, "onShippingResult",
                    "Shipping failed: " + event.getFailureReason());
            compensate(order, event.getFailureReason());
        }
    }

    // -----------------------------------------------------------------------
    // Compensation
    // -----------------------------------------------------------------------

    private void compensate(Order order, String reason) {
        transition(order, order.getSagaState(), SagaState.COMPENSATING, "compensate",
                "Initiating compensation: " + reason);
        order.setFailureReason(reason);
        orderRepository.save(order);

        OrderCancelledEvent cancelledEvent = new OrderCancelledEvent(
                UUID.randomUUID().toString(), order.getId(), order.getCorrelationId(), reason);
        saveOutboxEvent(order.getId(), "OrderCancelledEvent", TOPIC_ORDER_CANCELLED, cancelledEvent);

        transition(order, SagaState.COMPENSATING, SagaState.COMPENSATED, "compensate",
                "Compensation complete");
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private Order findOrder(String orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalStateException("Order not found: " + orderId));
    }

    private void transition(Order order, SagaState from, SagaState to,
                             String step, String details) {
        SagaLog sagaLog = new SagaLog(order.getId(), order.getCorrelationId(),
                from, to, step, details, true);
        sagaLogRepository.save(sagaLog);
        order.setSagaState(to);
        orderRepository.save(order);
        log.info("Order {} transitioned {} -> {} [{}]", order.getId(), from, to, step);
    }

    private void saveOutboxEvent(String aggregateId, String eventType, String topic, Object payload) {
        try {
            String json = objectMapper.writeValueAsString(payload);
            OutboxEvent outbox = new OutboxEvent(aggregateId, "Order", eventType, topic, json);
            outboxEventRepository.save(outbox);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Failed to serialize event " + eventType, e);
        }
    }
}
