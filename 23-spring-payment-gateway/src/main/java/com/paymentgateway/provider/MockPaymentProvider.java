package com.paymentgateway.provider;

import com.paymentgateway.domain.PaymentProvider;
import com.paymentgateway.domain.PaymentStatus;
import com.paymentgateway.dto.PaymentRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Mock provider — used in development and testing.
 * Selected when app.payment.provider=MOCK or missing.
 */
@Component
@ConditionalOnProperty(name = "app.payment.provider", havingValue = "MOCK", matchIfMissing = true)
public class MockPaymentProvider implements PaymentGatewayProvider {

    private static final Logger log = LoggerFactory.getLogger(MockPaymentProvider.class);

    @Override
    public ProviderPaymentResult createPayment(PaymentRequest request) {
        String mockId = "MOCK-PI-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
        String mockSecret = "mock_secret_" + UUID.randomUUID().toString().replace("-", "");
        log.info("[MOCK] Created payment: id={} amount={} {}", mockId, request.amount(), request.currency());
        return ProviderPaymentResult.success(mockId, mockSecret, null);
    }

    @Override
    public String refund(String providerPaymentId, BigDecimal amount, String currency, String reason) {
        String mockRefundId = "MOCK-RE-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
        log.info("[MOCK] Refunded: paymentId={} amount={} {} refundId={}", providerPaymentId, amount, currency, mockRefundId);
        return mockRefundId;
    }

    @Override
    public ProviderPaymentStatus getPaymentStatus(String providerPaymentId) {
        return new ProviderPaymentStatus(providerPaymentId, PaymentStatus.COMPLETED, null);
    }

    @Override
    public boolean verifyWebhookSignature(String rawPayload, String signature, String secret) {
        // Mock always considers webhooks valid in dev
        return true;
    }

    @Override
    public PaymentProvider providerName() {
        return PaymentProvider.MOCK;
    }

    @Override
    public boolean isHealthy() {
        return true;
    }
}
