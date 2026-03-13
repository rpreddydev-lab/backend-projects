package com.microservices.orderservice.controller;

import com.microservices.orderservice.dto.OrderDto;
import com.microservices.orderservice.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller for the Order API.
 *
 * <p>All routes are exposed via the API Gateway at {@code /api/orders/**}.
 * The gateway strips the {@code /api} prefix before forwarding here,
 * so the paths below are {@code /orders/**}.
 */
@RestController
@RequestMapping("/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    public ResponseEntity<OrderDto.Response> createOrder(
            @Valid @RequestBody OrderDto.CreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(orderService.createOrder(request));
    }

    @GetMapping("/{orderReference}")
    public ResponseEntity<OrderDto.Response> getOrder(
            @PathVariable String orderReference) {
        return ResponseEntity.ok(orderService.getOrder(orderReference));
    }

    @GetMapping("/customer/{customerId}")
    public ResponseEntity<List<OrderDto.Response>> getOrdersByCustomer(
            @PathVariable String customerId) {
        return ResponseEntity.ok(orderService.getOrdersByCustomer(customerId));
    }

    @DeleteMapping("/{orderReference}")
    public ResponseEntity<OrderDto.Response> cancelOrder(
            @PathVariable String orderReference) {
        return ResponseEntity.ok(orderService.cancelOrder(orderReference));
    }
}
