package com.paymentgateway.dto;

import com.paymentgateway.domain.Payment;
import com.paymentgateway.domain.PaymentMethod;
import com.paymentgateway.domain.PaymentProvider;
import com.paymentgateway.domain.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record PaymentDetailResponse(
    String id,
    BigDecimal amount,
    String currency,
    PaymentStatus status,
    PaymentProvider provider,
    PaymentMethod paymentMethod,
    String providerPaymentId,
    String clientSecret,
    String orderId,
    String customerEmail,
    String customerName,
    String customerPhone,
    String description,
    String approvalUrl,
    BigDecimal refundedAmount,
    int attempts,
    String failureReason,
    String failureCode,
    Instant authorizedAt,
    Instant capturedAt,
    Instant completedAt,
    Instant failedAt,
    Instant createdAt,
    Instant updatedAt,
    List<RefundResponse> refunds
) {
    public static PaymentDetailResponse from(Payment p, List<RefundResponse> refunds) {
        return new PaymentDetailResponse(
            p.getId(),
            p.getAmount(),
            p.getCurrency(),
            p.getStatus(),
            p.getProvider(),
            p.getPaymentMethod(),
            p.getProviderPaymentId(),
            p.getClientSecret(),
            p.getOrderId(),
            p.getCustomerEmail(),
            p.getCustomerName(),
            p.getCustomerPhone(),
            p.getDescription(),
            p.getApprovalUrl(),
            p.getRefundedAmount(),
            p.getAttempts(),
            p.getFailureReason(),
            p.getFailureCode(),
            p.getAuthorizedAt(),
            p.getCapturedAt(),
            p.getCompletedAt(),
            p.getFailedAt(),
            p.getCreatedAt(),
            p.getUpdatedAt(),
            refunds
        );
    }
}
