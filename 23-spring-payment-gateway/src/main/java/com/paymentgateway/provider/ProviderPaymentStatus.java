package com.paymentgateway.provider;

import com.paymentgateway.domain.PaymentStatus;

/**
 * Status snapshot retrieved from a provider.
 */
public record ProviderPaymentStatus(
    String providerPaymentId,
    PaymentStatus status,
    String failureReason
) {}
