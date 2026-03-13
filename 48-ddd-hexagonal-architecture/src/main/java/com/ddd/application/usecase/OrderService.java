package com.ddd.application.usecase;

import com.ddd.domain.event.DomainEvent;
import com.ddd.domain.model.CustomerId;
import com.ddd.domain.model.Order;
import com.ddd.domain.model.OrderItem;
import com.ddd.domain.port.in.OrderUseCase;
import com.ddd.domain.port.out.DomainEventPublisher;
import com.ddd.domain.port.out.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Application Service: OrderService.
 *
 * <p>Implements the primary port (OrderUseCase).
 * Orchestrates domain objects and calls secondary ports (repository, event publisher).
 *
 * <p>Application services are thin — they contain NO business logic.
 * Business rules live in the domain model (Order aggregate).</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class OrderService implements OrderUseCase {

    private final OrderRepository     orderRepository;
    private final DomainEventPublisher eventPublisher;

    @Override
    public Order createOrder(String customerId) {
        Order order = Order.create(CustomerId.of(customerId));
        Order saved = orderRepository.save(order);
        publishAndClearEvents(saved);
        log.info("Created order {} for customer {}", saved.getId(), customerId);
        return saved;
    }

    @Override
    public Order addItem(Long orderId, OrderItem item) {
        Order order = findOrThrow(orderId);
        order.addItem(item);
        Order saved = orderRepository.save(order);
        publishAndClearEvents(saved);
        return saved;
    }

    @Override
    public Order confirmOrder(Long orderId) {
        Order order = findOrThrow(orderId);
        order.confirm();
        Order saved = orderRepository.save(order);
        publishAndClearEvents(saved);
        log.info("Confirmed order {}", orderId);
        return saved;
    }

    @Override
    public Order cancelOrder(Long orderId, String reason) {
        Order order = findOrThrow(orderId);
        order.cancel(reason);
        Order saved = orderRepository.save(order);
        publishAndClearEvents(saved);
        log.info("Cancelled order {} — reason: {}", orderId, reason);
        return saved;
    }

    @Override
    public Order shipOrder(Long orderId) {
        Order order = findOrThrow(orderId);
        order.ship();
        Order saved = orderRepository.save(order);
        publishAndClearEvents(saved);
        return saved;
    }

    @Override
    public Order deliverOrder(Long orderId) {
        Order order = findOrThrow(orderId);
        order.deliver();
        Order saved = orderRepository.save(order);
        publishAndClearEvents(saved);
        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Order> findById(Long id) {
        return orderRepository.findById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Order> findByCustomerId(String customerId) {
        return orderRepository.findByCustomerId(customerId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Order> findAll() {
        return orderRepository.findAll();
    }

    // -------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------

    private Order findOrThrow(Long orderId) {
        return orderRepository.findById(orderId)
               .orElseThrow(() -> new IllegalArgumentException("Order not found: " + orderId));
    }

    private void publishAndClearEvents(Order order) {
        for (DomainEvent event : order.getDomainEvents()) {
            eventPublisher.publish(event);
        }
        order.clearDomainEvents();
    }
}
