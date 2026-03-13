package com.openapi.service;

import com.openapi.domain.Order;
import com.openapi.domain.OrderItem;
import com.openapi.domain.OrderStatus;
import com.openapi.domain.Product;
import com.openapi.dto.OrderRequest;
import com.openapi.dto.OrderResponse;
import com.openapi.repository.OrderRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class OrderService {

    private final OrderRepository orderRepo;
    private final ProductService productService;

    public OrderService(OrderRepository orderRepo, ProductService productService) {
        this.orderRepo      = orderRepo;
        this.productService = productService;
    }

    public List<OrderResponse> findAll() {
        return orderRepo.findAll().stream().map(OrderResponse::from).collect(Collectors.toList());
    }

    public OrderResponse findById(Long id) {
        return OrderResponse.from(getOrThrow(id));
    }

    public OrderResponse findByOrderNumber(String orderNumber) {
        return orderRepo.findByOrderNumber(orderNumber)
                .map(OrderResponse::from)
                .orElseThrow(() -> new EntityNotFoundException("Order not found: " + orderNumber));
    }

    public List<OrderResponse> findByCustomerEmail(String email) {
        return orderRepo.findByCustomerEmail(email).stream()
                .map(OrderResponse::from).collect(Collectors.toList());
    }

    public List<OrderResponse> findByStatus(OrderStatus status) {
        return orderRepo.findByStatus(status).stream()
                .map(OrderResponse::from).collect(Collectors.toList());
    }

    @Transactional
    public OrderResponse create(OrderRequest req) {
        String orderNumber = "ORD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Order order = new Order(orderNumber, req.getCustomerName(), req.getCustomerEmail());

        req.getItems().forEach(itemReq -> {
            Product product = productService.getOrThrow(itemReq.getProductId());
            order.addItem(new OrderItem(product, itemReq.getQuantity()));
        });

        return OrderResponse.from(orderRepo.save(order));
    }

    @Transactional
    public OrderResponse updateStatus(Long id, OrderStatus newStatus) {
        Order order = getOrThrow(id);
        if (order.getStatus() == OrderStatus.CANCELLED || order.getStatus() == OrderStatus.DELIVERED) {
            throw new IllegalStateException("Order in terminal state " + order.getStatus() + " cannot be updated");
        }
        order.setStatus(newStatus);
        return OrderResponse.from(orderRepo.save(order));
    }

    @Transactional
    public void cancel(Long id) {
        Order order = getOrThrow(id);
        if (order.getStatus() == OrderStatus.SHIPPED || order.getStatus() == OrderStatus.DELIVERED) {
            throw new IllegalStateException("Cannot cancel order in status: " + order.getStatus());
        }
        order.setStatus(OrderStatus.CANCELLED);
        orderRepo.save(order);
    }

    private Order getOrThrow(Long id) {
        return orderRepo.findById(id).orElseThrow(() -> new EntityNotFoundException("Order not found: " + id));
    }
}
