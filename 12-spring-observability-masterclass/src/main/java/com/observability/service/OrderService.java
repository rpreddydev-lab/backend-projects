package com.observability.service;

import com.observability.entity.Order;
import com.observability.metrics.OrderMetrics;
import com.observability.repository.OrderRepository;
import io.micrometer.observation.annotation.Observed;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;

/**
 * Order service with observability built in.
 *
 * Demonstrates:
 * - @Observed annotation: auto-creates a span + timer for the method
 *   (requires ObservationRegistry and AOP in context)
 * - Manual custom metrics recording via OrderMetrics
 * - Structured logging with MDC for trace correlation
 */
@Service
@Transactional(readOnly = true)
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orderRepository;
    private final OrderMetrics orderMetrics;

    public OrderService(OrderRepository orderRepository, OrderMetrics orderMetrics) {
        this.orderRepository = orderRepository;
        this.orderMetrics = orderMetrics;
    }

    public List<Order> findAll() {
        return orderRepository.findAll();
    }

    public Order findById(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Order not found: " + id));
    }

    public List<Order> findByStatus(Order.Status status) {
        return orderRepository.findByStatus(status);
    }

    /**
     * @Observed creates a Micrometer observation (span + timer) for this method.
     * The span will appear in distributed traces sent to Zipkin/Tempo.
     */
    @Transactional
    @Observed(name = "order.create", contextualName = "creating-order",
              lowCardinalityKeyValues = {"operation", "create"})
    public Order create(String product, Integer quantity, Double amount, String customerId) {
        log.info("Creating order: product={}, quantity={}, customer={}", product, quantity, customerId);

        Order order = orderRepository.save(new Order(product, quantity, amount, customerId));

        // Record business metric
        orderMetrics.recordOrderCreated(amount);

        log.info("Order created: id={}, amount={}", order.getId(), amount);
        return order;
    }

    @Transactional
    @Observed(name = "order.process", contextualName = "processing-order")
    public Order process(Long id) {
        Order order = findById(id);
        if (order.getStatus() != Order.Status.PENDING) {
            throw new IllegalStateException("Only PENDING orders can be processed, was: " + order.getStatus());
        }

        // Simulate processing — wrapped in a Timer
        orderMetrics.recordProcessingTime(() -> {
            order.setStatus(Order.Status.PROCESSING);
            orderRepository.save(order);
        });

        return order;
    }

    @Transactional
    public Order complete(Long id) {
        Order order = findById(id);
        if (order.getStatus() != Order.Status.PROCESSING) {
            throw new IllegalStateException("Only PROCESSING orders can be completed, was: " + order.getStatus());
        }
        order.setStatus(Order.Status.COMPLETED);
        return orderRepository.save(order);
    }

    @Transactional
    public Order cancel(Long id) {
        Order order = findById(id);
        if (order.getStatus() == Order.Status.COMPLETED) {
            throw new IllegalStateException("Cannot cancel a COMPLETED order");
        }
        order.setStatus(Order.Status.CANCELLED);
        orderMetrics.recordOrderCancelled();
        log.warn("Order cancelled: id={}", id);
        return orderRepository.save(order);
    }

    @Transactional
    public void delete(Long id) {
        if (!orderRepository.existsById(id)) {
            throw new NoSuchElementException("Order not found: " + id);
        }
        orderRepository.deleteById(id);
    }
}
