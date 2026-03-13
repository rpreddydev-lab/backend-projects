package com.ddd.adapter.in.web;

import com.ddd.domain.model.Order;
import com.ddd.domain.model.OrderItem;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Response DTO for Order — maps from domain model. */
public record OrderResponse(
        Long id,
        String customerId,
        String status,
        BigDecimal totalAmount,
        String currency,
        List<ItemResponse> items,
        Instant createdAt,
        Instant updatedAt
) {
    public record ItemResponse(
            Long id,
            String productId,
            String productName,
            int quantity,
            BigDecimal unitPrice,
            String currency,
            BigDecimal subtotal
    ) {}

    public static OrderResponse from(Order order) {
        List<ItemResponse> items = order.getItems().stream()
                .map(i -> new ItemResponse(
                        i.getId(),
                        i.getProductId(),
                        i.getProductName(),
                        i.getQuantity(),
                        i.getUnitPrice().amount(),
                        i.getUnitPrice().currency(),
                        i.subtotal().amount()))
                .toList();

        return new OrderResponse(
                order.getId(),
                order.getCustomerId().value(),
                order.getStatus().name(),
                order.getTotalAmount().amount(),
                order.getTotalAmount().currency(),
                items,
                order.getCreatedAt(),
                order.getUpdatedAt());
    }
}
