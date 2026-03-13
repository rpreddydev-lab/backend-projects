package com.paymentgateway.dto;

import com.paymentgateway.domain.Refund;
import com.paymentgateway.domain.RefundStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record RefundResponse(
    String id,
    String paymentId,
    BigDecimal amount,
    String currency,
    RefundStatus status,
    String providerRefundId,
    String reason,
    Instant createdAt
) {
    public static RefundResponse from(Refund r) {
        return new RefundResponse(
            r.getId(),
            r.getPayment().getId(),
            r.getAmount(),
            r.getCurrency(),
            r.getStatus(),
            r.getProviderRefundId(),
            r.getReason(),
            r.getCreatedAt()
        );
    }
}
