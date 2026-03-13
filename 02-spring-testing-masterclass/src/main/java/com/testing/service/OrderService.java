package com.testing.service;

import com.testing.dto.OrderItemRequest;
import com.testing.dto.OrderRequest;
import com.testing.dto.OrderResponse;
import com.testing.entity.Order;
import com.testing.entity.OrderItem;
import com.testing.repository.OrderRepository;
import com.testing.repository.ProductRepository;
import com.testing.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;

@Service
@Transactional(readOnly = true)
public class OrderService {

    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final NotificationService notificationService;

    public OrderService(OrderRepository orderRepository,
                        UserRepository userRepository,
                        ProductRepository productRepository,
                        NotificationService notificationService) {
        this.orderRepository = orderRepository;
        this.userRepository = userRepository;
        this.productRepository = productRepository;
        this.notificationService = notificationService;
    }

    public List<OrderResponse> findAll() {
        return orderRepository.findAll().stream().map(OrderResponse::from).toList();
    }

    public OrderResponse findById(Long id) {
        return orderRepository.findByIdWithDetails(id)
                .map(OrderResponse::from)
                .orElseThrow(() -> new NoSuchElementException("Order not found: " + id));
    }

    public List<OrderResponse> findByUser(Long userId) {
        return orderRepository.findByUserId(userId)
                .stream().map(OrderResponse::from).toList();
    }

    @Transactional
    public OrderResponse create(OrderRequest request) {
        var user = userRepository.findById(request.userId())
                .orElseThrow(() -> new NoSuchElementException("User not found: " + request.userId()));

        var order = new Order(user);

        for (OrderItemRequest itemReq : request.items()) {
            var product = productRepository.findById(itemReq.productId())
                    .orElseThrow(() -> new NoSuchElementException("Product not found: " + itemReq.productId()));
            if (product.getStockQuantity() < itemReq.quantity()) {
                throw new IllegalStateException(
                        "Insufficient stock for product: " + product.getName());
            }
            product.setStockQuantity(product.getStockQuantity() - itemReq.quantity());
            order.addItem(new OrderItem(product, itemReq.quantity()));
        }

        var saved = orderRepository.save(order);
        notificationService.notifyOrderCreated(saved.getId(), user.getEmail());
        return OrderResponse.from(saved);
    }

    @Transactional
    public OrderResponse updateStatus(Long id, Order.Status newStatus) {
        var order = orderRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Order not found: " + id));
        order.setStatus(newStatus);
        return OrderResponse.from(orderRepository.save(order));
    }
}
