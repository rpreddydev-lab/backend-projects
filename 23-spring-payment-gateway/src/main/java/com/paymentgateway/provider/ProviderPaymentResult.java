package com.paymentgateway.provider;

import com.paymentgateway.domain.PaymentStatus;

import java.math.BigDecimal;

/**
 * Result returned by a provider after creating a payment.
 */
public record ProviderPaymentResult(
    String providerPaymentId,
    String clientSecret,
    String approvalUrl,
    PaymentStatus status,
    String failureReason,
    String failureCode
) {
    public static ProviderPaymentResult success(String providerPaymentId, String clientSecret, String approvalUrl) {
        return new ProviderPaymentResult(providerPaymentId, clientSecret, approvalUrl, PaymentStatus.PROCESSING, null, null);
    }

    public static ProviderPaymentResult pending(String providerPaymentId, String approvalUrl) {
        return new ProviderPaymentResult(providerPaymentId, null, approvalUrl, PaymentStatus.PENDING, null, null);
    }

    public static ProviderPaymentResult captured(String providerPaymentId) {
        return new ProviderPaymentResult(providerPaymentId, null, null, PaymentStatus.CAPTURED, null, null);
    }

    public static ProviderPaymentResult failed(String reason, String code) {
        return new ProviderPaymentResult(null, null, null, PaymentStatus.FAILED, reason, code);
    }
}
