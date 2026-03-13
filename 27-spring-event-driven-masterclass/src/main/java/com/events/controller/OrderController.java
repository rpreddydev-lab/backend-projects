package com.events.controller;

import com.events.dto.CreateOrderRequest;
import com.events.model.Order;
import com.events.service.OrderService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * OrderController — REST façade over OrderService.
 *
 * Each endpoint triggers a different event-driven flow:
 *
 * POST /api/orders          → OrderCreatedEvent (sync + outbox + async)
 * PUT  /api/orders/{id}/ship     → OrderShippedEvent + PaymentProcessedEvent
 * PUT  /api/orders/{id}/cancel   → OrderCancelledEvent
 */
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    public ResponseEntity<Order> createOrder(@RequestBody CreateOrderRequest request) {
        Order order = orderService.createOrder(request);
        return ResponseEntity.status(201).body(order);
    }

    @PutMapping("/{id}/ship")
    public Order shipOrder(@PathVariable Long id) {
        return orderService.shipOrder(id);
    }

    @PutMapping("/{id}/cancel")
    public Order cancelOrder(@PathVariable Long id,
                              @RequestParam(defaultValue = "Customer request") String reason) {
        return orderService.cancelOrder(id, reason);
    }

    @GetMapping("/{id}")
    public Order getOrder(@PathVariable Long id) {
        return orderService.getOrder(id);
    }

    @GetMapping
    public List<Order> getAllOrders() {
        return orderService.getAllOrders();
    }

    @GetMapping("/event-patterns")
    public Map<String, Object> eventPatterns() {
        return Map.of(
                "patterns", List.of(
                        "ApplicationEvent + ApplicationEventPublisher (sync, in-transaction)",
                        "@EventListener with @Order(1/2/3) — ordered execution",
                        "@TransactionalEventListener BEFORE_COMMIT, AFTER_COMMIT, AFTER_ROLLBACK",
                        "@Async + @EventListener — non-blocking listener on thread pool",
                        "Transactional Outbox Pattern — durable event storage",
                        "POJO events (PayloadApplicationEvent) — no ApplicationEvent subclass needed",
                        "Event chaining — listener publishes secondary events"
                ),
                "endpoints", Map.of(
                        "POST /api/orders", "create order → fires OrderCreatedEvent chain",
                        "PUT /api/orders/{id}/ship", "ship → OrderShippedEvent + PaymentProcessedEvent",
                        "PUT /api/orders/{id}/cancel", "cancel → OrderCancelledEvent",
                        "POST /api/users/register", "register → UserRegisteredEvent",
                        "GET /api/outbox", "view outbox events"
                )
        );
    }
}
