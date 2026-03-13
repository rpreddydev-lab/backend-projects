package com.paymentgateway.provider;

import com.paymentgateway.domain.PaymentMethod;
import com.paymentgateway.domain.PaymentProvider;
import com.paymentgateway.domain.PaymentStatus;
import com.paymentgateway.dto.PaymentRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("MockPaymentProvider Tests")
class MockPaymentProviderTest {

    private MockPaymentProvider provider;

    @BeforeEach
    void setUp() {
        provider = new MockPaymentProvider();
    }

    @Test
    @DisplayName("createPayment returns PROCESSING result with MOCK- prefixed ID")
    void createPayment_returnsSuccessResult() {
        PaymentRequest request = new PaymentRequest(
            BigDecimal.valueOf(100.00), "USD", "test@example.com",
            "Test User", null, "Test payment", "ORDER-001",
            PaymentMethod.CREDIT_CARD, null, null, null
        );

        ProviderPaymentResult result = provider.createPayment(request);

        assertThat(result).isNotNull();
        assertThat(result.providerPaymentId()).startsWith("MOCK-PI-");
        assertThat(result.clientSecret()).startsWith("mock_secret_");
        assertThat(result.status()).isEqualTo(PaymentStatus.PROCESSING);
        assertThat(result.failureReason()).isNull();
    }

    @Test
    @DisplayName("refund returns MOCK- prefixed refund ID")
    void refund_returnsMockRefundId() {
        String refundId = provider.refund("MOCK-PI-ABC123", BigDecimal.valueOf(50.00), "USD", "Test refund");
        assertThat(refundId).startsWith("MOCK-RE-");
    }

    @Test
    @DisplayName("getPaymentStatus always returns COMPLETED")
    void getPaymentStatus_returnsCompleted() {
        ProviderPaymentStatus status = provider.getPaymentStatus("MOCK-PI-XYZ");
        assertThat(status.status()).isEqualTo(PaymentStatus.COMPLETED);
        assertThat(status.providerPaymentId()).isEqualTo("MOCK-PI-XYZ");
    }

    @Test
    @DisplayName("verifyWebhookSignature always returns true for mock")
    void verifyWebhookSignature_alwaysTrue() {
        boolean valid = provider.verifyWebhookSignature("payload", "anysig", "anysecret");
        assertThat(valid).isTrue();
    }

    @Test
    @DisplayName("providerName returns MOCK")
    void providerName_returnsMock() {
        assertThat(provider.providerName()).isEqualTo(PaymentProvider.MOCK);
    }

    @Test
    @DisplayName("isHealthy always returns true")
    void isHealthy_alwaysTrue() {
        assertThat(provider.isHealthy()).isTrue();
    }

    @Test
    @DisplayName("two createPayment calls return different IDs")
    void createPayment_uniqueIds() {
        PaymentRequest request = new PaymentRequest(
            BigDecimal.valueOf(50.00), "EUR", "user@test.com",
            null, null, null, "ORDER-002",
            null, null, null, null
        );

        ProviderPaymentResult r1 = provider.createPayment(request);
        ProviderPaymentResult r2 = provider.createPayment(request);

        assertThat(r1.providerPaymentId()).isNotEqualTo(r2.providerPaymentId());
    }
}
