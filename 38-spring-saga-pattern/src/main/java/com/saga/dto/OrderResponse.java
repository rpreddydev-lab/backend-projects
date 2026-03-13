package com.saga.dto;

import com.saga.model.Order;
import com.saga.model.SagaState;

import java.math.BigDecimal;
import java.time.Instant;

public record OrderResponse(
        String id,
        String customerId,
        String productId,
        int quantity,
        BigDecimal amount,
        SagaState sagaState,
        String correlationId,
        String failureReason,
        Instant createdAt,
        Instant updatedAt
) {
    public static OrderResponse from(Order order) {
        return new OrderResponse(
                order.getId(),
                order.getCustomerId(),
                order.getProductId(),
                order.getQuantity(),
                order.getAmount(),
                order.getSagaState(),
                order.getCorrelationId(),
                order.getFailureReason(),
                order.getCreatedAt(),
                order.getUpdatedAt()
        );
    }
}
