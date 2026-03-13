package com.resilience.controller;

import com.resilience.model.Order;
import com.resilience.service.OrderService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * REST API for Order + RateLimiter demos.
 *
 * Try sending more than 5 requests within 10 seconds:
 *   POST /api/orders  (configured limit: 5 per 10s)
 *
 * Requests beyond the limit get HTTP 429 or are saved as RATE_LIMITED orders.
 * Watch /actuator/metrics/resilience4j.ratelimiter.* for metrics.
 */
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    public List<Order> findAll() {
        return orderService.findAll();
    }

    @GetMapping("/{id}")
    public ResponseEntity<Order> getOrder(@PathVariable Long id) {
        return ResponseEntity.ok(orderService.getOrder(id));
    }

    /** Demo: @RateLimiter — limited to 5 calls per 10 seconds */
    @PostMapping
    public ResponseEntity<Order> createOrder(@RequestBody Map<String, Object> body) {
        String productName = (String) body.get("productName");
        Integer quantity = (Integer) body.get("quantity");
        BigDecimal amount = new BigDecimal(body.get("totalAmount").toString());
        Order order = orderService.createOrder(productName, quantity, amount);
        return ResponseEntity.ok(order);
    }
}
