package com.native2.service;

import com.native2.api.dto.OrderItemRequest;
import com.native2.api.dto.OrderRequest;
import com.native2.api.dto.OrderResponse;
import com.native2.domain.Order;
import com.native2.domain.OrderItem;
import com.native2.domain.OrderStatus;
import com.native2.domain.Product;
import com.native2.repository.OrderRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Business logic for order management.
 */
@Service
@Transactional(readOnly = true)
public class OrderService {

    private final OrderRepository orderRepository;
    private final ProductService productService;

    public OrderService(OrderRepository orderRepository, ProductService productService) {
        this.orderRepository = orderRepository;
        this.productService  = productService;
    }

    public List<OrderResponse> findAll() {
        return orderRepository.findAll().stream()
                .map(OrderResponse::from)
                .collect(Collectors.toList());
    }

    public OrderResponse findById(Long id) {
        return OrderResponse.from(getOrderOrThrow(id));
    }

    public List<OrderResponse> findByCustomerEmail(String email) {
        return orderRepository.findByCustomerEmail(email).stream()
                .map(OrderResponse::from)
                .collect(Collectors.toList());
    }

    public List<OrderResponse> findByStatus(OrderStatus status) {
        return orderRepository.findByStatus(status).stream()
                .map(OrderResponse::from)
                .collect(Collectors.toList());
    }

    @Transactional
    public OrderResponse create(OrderRequest request) {
        Order order = new Order(request.getCustomerName(), request.getCustomerEmail());

        for (OrderItemRequest itemReq : request.getItems()) {
            Product product = productService.getProductOrThrow(itemReq.getProductId());
            OrderItem item  = new OrderItem(product, itemReq.getQuantity());
            order.addItem(item);
        }

        return OrderResponse.from(orderRepository.save(order));
    }

    @Transactional
    public OrderResponse updateStatus(Long id, OrderStatus newStatus) {
        Order order = getOrderOrThrow(id);
        validateStatusTransition(order.getStatus(), newStatus);
        order.setStatus(newStatus);
        return OrderResponse.from(orderRepository.save(order));
    }

    @Transactional
    public void cancel(Long id) {
        Order order = getOrderOrThrow(id);
        if (order.getStatus() == OrderStatus.SHIPPED || order.getStatus() == OrderStatus.DELIVERED) {
            throw new IllegalStateException(
                    "Cannot cancel order in status: " + order.getStatus());
        }
        order.setStatus(OrderStatus.CANCELLED);
        orderRepository.save(order);
    }

    // ── Internal helpers ───────────────────────────────────────────────────

    private Order getOrderOrThrow(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Order not found: " + id));
    }

    private void validateStatusTransition(OrderStatus current, OrderStatus next) {
        // Simple forward-only transition guard
        if (current == OrderStatus.CANCELLED || current == OrderStatus.DELIVERED) {
            throw new IllegalStateException(
                    "Order in terminal state " + current + " cannot be updated.");
        }
    }
}
