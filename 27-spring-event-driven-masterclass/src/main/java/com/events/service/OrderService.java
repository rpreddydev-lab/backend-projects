package com.events.service;

import com.events.dto.CreateOrderRequest;
import com.events.event.*;
import com.events.model.Order;
import com.events.model.OutboxEvent;
import com.events.repository.OrderRepository;
import com.events.repository.OutboxEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * OrderService — demonstrates multiple event-publishing patterns:
 *
 * 1. {@code ApplicationEventPublisher.publishEvent()} — synchronous, in-thread.
 *    All sync listeners run before the method returns. If a listener throws,
 *    the transaction rolls back (since we're inside @Transactional).
 *
 * 2. Outbox pattern — an OutboxEvent row is inserted in the SAME transaction
 *    so it is persisted atomically with the Order.
 *
 * 3. POJO event via {@code publishEvent(Object)} — Spring 4.2+ wraps it in
 *    a PayloadApplicationEvent automatically.
 */
@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orderRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final ApplicationEventPublisher eventPublisher;

    public OrderService(OrderRepository orderRepository,
                        OutboxEventRepository outboxEventRepository,
                        ApplicationEventPublisher eventPublisher) {
        this.orderRepository = orderRepository;
        this.outboxEventRepository = outboxEventRepository;
        this.eventPublisher = eventPublisher;
    }

    /**
     * Creates an order, publishes {@link OrderCreatedEvent} synchronously,
     * AND inserts an OutboxEvent in the same transaction.
     */
    @Transactional
    public Order createOrder(CreateOrderRequest request) {
        Order order = new Order(
                request.getCustomerEmail(),
                request.getProductName(),
                request.getQuantity(),
                request.getTotalAmount());

        Order saved = orderRepository.save(order);
        log.info("Order created: id={}", saved.getId());

        // 1. Synchronous event (all sync listeners run NOW, inside this tx)
        eventPublisher.publishEvent(new OrderCreatedEvent(this, saved));

        // 2. Outbox event row (persisted atomically with the order)
        outboxEventRepository.save(new OutboxEvent(
                "Order", String.valueOf(saved.getId()), "OrderCreated",
                buildPayload(saved)));

        return saved;
    }

    /**
     * Ships an order. Publishes {@link OrderShippedEvent} and a POJO
     * {@link PaymentProcessedEvent}.
     */
    @Transactional
    public Order shipOrder(Long orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found: " + orderId));

        order.ship();
        orderRepository.save(order);

        String trackingNumber = "TRK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        eventPublisher.publishEvent(new OrderShippedEvent(this, order, trackingNumber));

        // POJO event — Spring wraps in PayloadApplicationEvent
        eventPublisher.publishEvent(new PaymentProcessedEvent(
                order.getId(), "PAY-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                PaymentProcessedEvent.Status.SUCCESS, order.getTotalAmount()));

        outboxEventRepository.save(new OutboxEvent(
                "Order", String.valueOf(order.getId()), "OrderShipped",
                buildPayload(order)));

        return order;
    }

    /**
     * Cancels an order. Publishes {@link OrderCancelledEvent}.
     */
    @Transactional
    public Order cancelOrder(Long orderId, String reason) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found: " + orderId));

        order.cancel();
        orderRepository.save(order);
        eventPublisher.publishEvent(new OrderCancelledEvent(this, order, reason));

        outboxEventRepository.save(new OutboxEvent(
                "Order", String.valueOf(order.getId()), "OrderCancelled",
                buildPayload(order)));

        return order;
    }

    @Transactional(readOnly = true)
    public Order getOrder(Long orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found: " + orderId));
    }

    @Transactional(readOnly = true)
    public List<Order> getAllOrders() {
        return orderRepository.findAll();
    }

    // Simple JSON-like payload builder (avoids ObjectMapper dependency in service layer)
    private String buildPayload(Order order) {
        return String.format(
                "{\"id\":%d,\"customerEmail\":\"%s\",\"productName\":\"%s\",\"status\":\"%s\",\"totalAmount\":%s}",
                order.getId(), order.getCustomerEmail(), order.getProductName(),
                order.getStatus(), order.getTotalAmount());
    }
}
