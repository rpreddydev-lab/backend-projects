package com.testing.dto;

import com.testing.entity.Order;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record OrderResponse(
        Long id,
        Long userId,
        String userName,
        Order.Status status,
        BigDecimal totalAmount,
        LocalDateTime createdAt,
        List<OrderItemResponse> items
) {
    public record OrderItemResponse(Long productId, String productName, int quantity, BigDecimal unitPrice) {}

    public static OrderResponse from(Order o) {
        var itemResponses = o.getItems().stream()
                .map(i -> new OrderItemResponse(
                        i.getProduct().getId(),
                        i.getProduct().getName(),
                        i.getQuantity(),
                        i.getUnitPrice()))
                .toList();
        return new OrderResponse(
                o.getId(),
                o.getUser().getId(),
                o.getUser().getName(),
                o.getStatus(),
                o.getTotalAmount(),
                o.getCreatedAt(),
                itemResponses);
    }
}
