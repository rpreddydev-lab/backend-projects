package com.paymentgateway.provider;

import com.paymentgateway.domain.PaymentProvider;
import com.paymentgateway.dto.PaymentRequest;

import java.math.BigDecimal;

/**
 * Strategy interface for all payment gateway providers.
 */
public interface PaymentGatewayProvider {

    /**
     * Initiates a payment and returns the result.
     */
    ProviderPaymentResult createPayment(PaymentRequest request);

    /**
     * Issues a refund for a provider payment ID.
     * Returns the provider-assigned refund ID.
     */
    String refund(String providerPaymentId, BigDecimal amount, String currency, String reason);

    /**
     * Retrieves the current status of a payment from the provider.
     */
    ProviderPaymentStatus getPaymentStatus(String providerPaymentId);

    /**
     * Verifies a webhook signature from this provider.
     */
    boolean verifyWebhookSignature(String rawPayload, String signature, String secret);

    /**
     * Returns the canonical enum for this provider.
     */
    PaymentProvider providerName();

    /**
     * Health check — true if the provider is reachable.
     */
    boolean isHealthy();
}
