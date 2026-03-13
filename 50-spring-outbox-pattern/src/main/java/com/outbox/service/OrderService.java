package com.outbox.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.outbox.domain.*;
import com.outbox.dto.OrderResponse;
import com.outbox.dto.PlaceOrderRequest;
import com.outbox.exception.OrderNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/**
 * Order service demonstrating the Transactional Outbox Pattern.
 *
 * <p>Key principle: the Order row and the OutboxEvent row are written within
 * the <em>same database transaction</em>. Either both succeed or both fail.
 * This eliminates the dual-write problem where the DB write succeeds but
 * the Kafka publish fails (or vice versa).</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class OrderService {

    private final OrderRepository orderRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    public List<OrderResponse> findAll() {
        return orderRepository.findAll().stream().map(this::toResponse).toList();
    }

    public OrderResponse findById(Long id) {
        return orderRepository.findById(id)
                .map(this::toResponse)
                .orElseThrow(() -> new OrderNotFoundException(id));
    }

    /**
     * Places an order AND writes an outbox event atomically.
     *
     * <p>Both writes happen within a single transaction. If the transaction
     * rolls back, neither the order nor the outbox event will be persisted.</p>
     */
    @Transactional
    public OrderResponse placeOrder(PlaceOrderRequest request) {
        log.info("Placing order for customer={} product={} qty={}",
                request.getCustomerId(), request.getProductId(), request.getQuantity());

        // Step 1: Save the order
        Order order = Order.builder()
                .customerId(request.getCustomerId())
                .productId(request.getProductId())
                .quantity(request.getQuantity())
                .status(OrderStatus.PENDING)
                .build();
        order = orderRepository.save(order);

        // Step 2: Write an outbox event in the SAME transaction
        OutboxEvent event = OutboxEvent.builder()
                .aggregateType("Order")
                .aggregateId(String.valueOf(order.getId()))
                .eventType("ORDER_PLACED")
                .payload(buildPayload(order))
                .build();
        outboxEventRepository.save(event);

        log.info("Order {} created with outbox event queued", order.getId());
        return toResponse(order);
    }

    @Transactional
    public OrderResponse cancelOrder(Long id) {
        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new OrderNotFoundException(id));

        if (order.getStatus() == OrderStatus.CANCELLED) {
            log.warn("Order {} is already cancelled — ignoring duplicate cancel", id);
            return toResponse(order);
        }

        order.setStatus(OrderStatus.CANCELLED);
        order = orderRepository.save(order);

        // Write cancellation event to outbox atomically
        OutboxEvent event = OutboxEvent.builder()
                .aggregateType("Order")
                .aggregateId(String.valueOf(order.getId()))
                .eventType("ORDER_CANCELLED")
                .payload(buildPayload(order))
                .build();
        outboxEventRepository.save(event);

        log.info("Order {} cancelled with outbox event queued", id);
        return toResponse(order);
    }

    public long pendingEventCount() {
        return outboxEventRepository.countByProcessedFalse();
    }

    private String buildPayload(Order order) {
        try {
            return objectMapper.writeValueAsString(Map.of(
                    "orderId", order.getId(),
                    "customerId", order.getCustomerId(),
                    "productId", order.getProductId(),
                    "quantity", order.getQuantity(),
                    "status", order.getStatus().name()
            ));
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize outbox payload for order {}", order.getId(), e);
            throw new IllegalStateException("Failed to serialize outbox event payload", e);
        }
    }

    private OrderResponse toResponse(Order o) {
        return OrderResponse.builder()
                .id(o.getId())
                .customerId(o.getCustomerId())
                .productId(o.getProductId())
                .quantity(o.getQuantity())
                .status(o.getStatus())
                .createdAt(o.getCreatedAt())
                .build();
    }
}
