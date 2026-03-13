package com.resilience.service;

import com.resilience.model.Order;
import com.resilience.repository.OrderRepository;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

/**
 * Demonstrates the RateLimiter pattern.
 *
 * @RateLimiter limits how many calls can pass through per time window.
 * Configured in application.yml:
 *   limitForPeriod:     5 calls
 *   limitRefreshPeriod: 10s
 *   timeoutDuration:    0s  (fail immediately when limit is exceeded)
 *
 * When the rate limit is exceeded, RequestNotPermitted is thrown and the
 * fallback returns an HTTP 429-style response.
 */
@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);
    private static final String RL_NAME = "orderService";

    private final OrderRepository orderRepository;

    public OrderService(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    public List<Order> findAll() {
        return orderRepository.findAll();
    }

    /**
     * Creates a new order — rate-limited to prevent order flooding.
     */
    @RateLimiter(name = RL_NAME, fallbackMethod = "createOrderFallback")
    public Order createOrder(String productName, Integer quantity, BigDecimal totalAmount) {
        log.info("Creating order: product={}, qty={}, total={}", productName, quantity, totalAmount);
        Order order = new Order(productName, quantity, totalAmount);
        order.setStatus(Order.OrderStatus.CONFIRMED);
        return orderRepository.save(order);
    }

    /**
     * Fallback: rate limit exceeded.
     * Saves the order as RATE_LIMITED status for later processing.
     */
    public Order createOrderFallback(String productName, Integer quantity,
                                     BigDecimal totalAmount, Throwable ex) {
        log.warn("Rate limit exceeded for orderService — order queued. Cause: {}", ex.getMessage());
        Order order = new Order(productName, quantity, totalAmount);
        order.setStatus(Order.OrderStatus.RATE_LIMITED);
        return orderRepository.save(order);
    }

    /**
     * Get order summary — also rate-limited (read path protection).
     */
    @RateLimiter(name = RL_NAME, fallbackMethod = "getOrderFallback")
    public Order getOrder(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Order not found: " + id));
    }

    public Order getOrderFallback(Long id, Throwable ex) {
        log.warn("Rate limit hit for getOrder {} — returning empty placeholder", id);
        Order placeholder = new Order("RATE_LIMITED", 0, BigDecimal.ZERO);
        placeholder.setStatus(Order.OrderStatus.RATE_LIMITED);
        return placeholder;
    }
}
