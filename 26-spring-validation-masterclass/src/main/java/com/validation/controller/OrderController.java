package com.validation.controller;

import com.validation.dto.OrderRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.Map;

/**
 * OrderController — demonstrates:
 * 1. @Valid on @RequestBody with @ValidDateRange cross-field validation
 * 2. @Valid on nested collection items (List<OrderItem>)
 */
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    /**
     * POST /api/orders
     * Validates:
     * - customerName, customerEmail (simple constraints)
     * - startDate, deliveryDate (date constraints + @ValidDateRange cross-field)
     * - items (not empty, each item validated with @Valid)
     */
    @PostMapping
    public ResponseEntity<Map<String, Object>> createOrder(@Valid @RequestBody OrderRequest request) {
        // Calculate total
        BigDecimal total = request.getItems().stream()
                .map(item -> item.getUnitPrice()
                        .multiply(BigDecimal.valueOf(item.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Apply discount
        BigDecimal discount = request.getDiscountPercent() != null
                ? request.getDiscountPercent() : BigDecimal.ZERO;
        BigDecimal finalTotal = total.multiply(
                BigDecimal.ONE.subtract(discount.divide(BigDecimal.valueOf(100))));

        return ResponseEntity.ok(Map.of(
                "customerName",    request.getCustomerName(),
                "customerEmail",   request.getCustomerEmail(),
                "deliveryDate",    request.getDeliveryDate().toString(),
                "itemCount",       request.getItems().size(),
                "subtotal",        total,
                "discountPercent", discount,
                "total",           finalTotal.setScale(2, java.math.RoundingMode.HALF_UP)
        ));
    }
}
