package com.paymentgateway.dto;

import com.paymentgateway.domain.Payment;
import com.paymentgateway.domain.PaymentMethod;
import com.paymentgateway.domain.PaymentProvider;
import com.paymentgateway.domain.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record PaymentResponse(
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
    String approvalUrl,
    BigDecimal refundedAmount,
    String failureReason,
    Instant createdAt
) {
    public static PaymentResponse from(Payment p) {
        return new PaymentResponse(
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
            p.getApprovalUrl(),
            p.getRefundedAmount(),
            p.getFailureReason(),
            p.getCreatedAt()
        );
    }
}
