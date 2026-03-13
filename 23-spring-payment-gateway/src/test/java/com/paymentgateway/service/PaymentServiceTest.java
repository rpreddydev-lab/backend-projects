package com.paymentgateway.service;

import com.paymentgateway.config.PaymentProperties;
import com.paymentgateway.domain.*;
import com.paymentgateway.dto.PaymentRequest;
import com.paymentgateway.dto.PaymentResponse;
import com.paymentgateway.dto.PaymentStatsDto;
import com.paymentgateway.exception.PaymentNotFoundException;
import com.paymentgateway.exception.PaymentStateException;
import com.paymentgateway.provider.MockPaymentProvider;
import com.paymentgateway.provider.PaymentGatewayProvider;
import com.paymentgateway.provider.PaymentProviderException;
import com.paymentgateway.provider.ProviderPaymentResult;
import com.paymentgateway.repository.PaymentRepository;
import com.paymentgateway.repository.RefundRepository;
import com.paymentgateway.repository.WebhookEventRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("PaymentService Tests")
class PaymentServiceTest {

    @Mock private PaymentGatewayProvider provider;
    @Mock private PaymentRepository paymentRepository;
    @Mock private RefundRepository refundRepository;
    @Mock private WebhookEventRepository webhookEventRepository;

    private PaymentService paymentService;
    private PaymentProperties props;

    @BeforeEach
    void setUp() {
        props = new PaymentProperties();
        props.setProvider(PaymentProvider.MOCK);
        props.setMaxRetryAttempts(3);
        props.setPaymentTimeoutMinutes(30);

        when(provider.providerName()).thenReturn(PaymentProvider.MOCK);
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        paymentService = new PaymentService(
            provider, props, paymentRepository, refundRepository,
            webhookEventRepository, new SimpleMeterRegistry()
        );
    }

    @Test
    @DisplayName("initiatePayment creates and persists a payment successfully")
    void initiatePayment_success() {
        PaymentRequest request = buildRequest("ORDER-001", null);
        when(provider.createPayment(any())).thenReturn(
            ProviderPaymentResult.success("MOCK-PI-001", "secret_001", null)
        );

        PaymentResponse response = paymentService.initiatePayment(request);

        assertThat(response).isNotNull();
        assertThat(response.orderId()).isEqualTo("ORDER-001");
        assertThat(response.status()).isIn(PaymentStatus.PROCESSING, PaymentStatus.CAPTURED, PaymentStatus.COMPLETED);
        verify(paymentRepository, atLeastOnce()).save(any(Payment.class));
    }

    @Test
    @DisplayName("initiatePayment with idempotency key returns existing payment on duplicate")
    void initiatePayment_idempotencyKeyReturnsExisting() {
        Payment existing = buildSavedPayment("pay-dup-1", PaymentStatus.PROCESSING);
        when(paymentRepository.findByIdempotencyKey("idem-key-1")).thenReturn(Optional.of(existing));

        PaymentRequest request = buildRequest("ORDER-DUP", "idem-key-1");
        PaymentResponse response = paymentService.initiatePayment(request);

        assertThat(response.id()).isEqualTo("pay-dup-1");
        verify(provider, never()).createPayment(any());
    }

    @Test
    @DisplayName("initiatePayment marks payment as FAILED when provider throws")
    void initiatePayment_providerThrows_marksAsFailed() {
        PaymentRequest request = buildRequest("ORDER-FAIL", null);
        when(provider.createPayment(any())).thenThrow(new PaymentProviderException("Gateway error", "GATEWAY_ERR"));

        assertThatThrownBy(() -> paymentService.initiatePayment(request))
            .isInstanceOf(PaymentProviderException.class)
            .hasMessageContaining("Gateway error");

        verify(paymentRepository, atLeastOnce()).save(argThat(p ->
            p.getStatus() == PaymentStatus.FAILED
        ));
    }

    @Test
    @DisplayName("cancelPayment succeeds for PENDING payment")
    void cancelPayment_success() {
        Payment payment = buildSavedPayment("pay-cancel-1", PaymentStatus.PENDING);
        when(paymentRepository.findById("pay-cancel-1")).thenReturn(Optional.of(payment));

        PaymentResponse response = paymentService.cancelPayment("pay-cancel-1");
        assertThat(response.status()).isEqualTo(PaymentStatus.CANCELLED);
    }

    @Test
    @DisplayName("cancelPayment throws PaymentStateException for COMPLETED payment")
    void cancelPayment_invalidState_throwsException() {
        Payment payment = buildSavedPayment("pay-c-2", PaymentStatus.COMPLETED);
        when(paymentRepository.findById("pay-c-2")).thenReturn(Optional.of(payment));

        assertThatThrownBy(() -> paymentService.cancelPayment("pay-c-2"))
            .isInstanceOf(PaymentStateException.class);
    }

    @Test
    @DisplayName("capturePayment succeeds for AUTHORIZED payment")
    void capturePayment_success() {
        Payment payment = buildSavedPayment("pay-auth-1", PaymentStatus.AUTHORIZED);
        when(paymentRepository.findById("pay-auth-1")).thenReturn(Optional.of(payment));

        PaymentResponse response = paymentService.capturePayment("pay-auth-1");
        assertThat(response.status()).isEqualTo(PaymentStatus.CAPTURED);
    }

    @Test
    @DisplayName("capturePayment throws for non-AUTHORIZED payment")
    void capturePayment_nonAuthorized_throws() {
        Payment payment = buildSavedPayment("pay-c-3", PaymentStatus.PENDING);
        when(paymentRepository.findById("pay-c-3")).thenReturn(Optional.of(payment));

        assertThatThrownBy(() -> paymentService.capturePayment("pay-c-3"))
            .isInstanceOf(PaymentStateException.class);
    }

    @Test
    @DisplayName("retryPayment throws for non-FAILED payment")
    void retryPayment_nonFailed_throws() {
        Payment payment = buildSavedPayment("pay-r-1", PaymentStatus.PENDING);
        when(paymentRepository.findById("pay-r-1")).thenReturn(Optional.of(payment));

        assertThatThrownBy(() -> paymentService.retryPayment("pay-r-1"))
            .isInstanceOf(PaymentStateException.class);
    }

    @Test
    @DisplayName("retryPayment throws when max attempts exhausted")
    void retryPayment_maxAttemptsExhausted_throws() {
        Payment payment = buildSavedPayment("pay-r-2", PaymentStatus.FAILED);
        payment.setAttempts(3);
        payment.setMaxAttempts(3);
        when(paymentRepository.findById("pay-r-2")).thenReturn(Optional.of(payment));

        assertThatThrownBy(() -> paymentService.retryPayment("pay-r-2"))
            .isInstanceOf(PaymentStateException.class)
            .hasMessageContaining("max retry");
    }

    @Test
    @DisplayName("getPaymentDetail throws PaymentNotFoundException for unknown ID")
    void getPaymentDetail_notFound_throws() {
        when(paymentRepository.findById("unknown-id")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> paymentService.getPaymentDetail("unknown-id"))
            .isInstanceOf(PaymentNotFoundException.class);
    }

    @Test
    @DisplayName("listPayments returns paginated results")
    void listPayments_returnsPaginatedResults() {
        Payment payment = buildSavedPayment("pay-list-1", PaymentStatus.COMPLETED);
        when(paymentRepository.findAll(any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of(payment)));

        var page = paymentService.listPayments(Pageable.ofSize(10));
        assertThat(page.getTotalElements()).isEqualTo(1);
    }

    @Test
    @DisplayName("getStats returns aggregated statistics")
    void getStats_returnsStats() {
        when(paymentRepository.countGroupedByStatus()).thenReturn(Collections.emptyList());
        when(paymentRepository.countGroupedByProvider()).thenReturn(Collections.emptyList());
        when(paymentRepository.sumAmountByStatus(PaymentStatus.COMPLETED)).thenReturn(BigDecimal.ZERO);
        when(paymentRepository.sumAmountByStatus(PaymentStatus.REFUNDED)).thenReturn(BigDecimal.ZERO);
        when(paymentRepository.countSince(any())).thenReturn(5L);
        when(paymentRepository.count()).thenReturn(10L);
        when(webhookEventRepository.countByProcessed(false)).thenReturn(0L);

        PaymentStatsDto stats = paymentService.getStats();
        assertThat(stats.totalPayments()).isEqualTo(10L);
        assertThat(stats.todayPayments()).isEqualTo(5L);
    }

    // ---- Helpers ----

    private PaymentRequest buildRequest(String orderId, String idempotencyKey) {
        return new PaymentRequest(
            BigDecimal.valueOf(150.00), "USD", "customer@test.com",
            "Test Customer", "+14155550000", "Test payment", orderId,
            PaymentMethod.CREDIT_CARD, idempotencyKey, null, null
        );
    }

    private Payment buildSavedPayment(String id, PaymentStatus status) {
        Payment payment = new Payment();
        payment.setId(id);
        payment.setAmount(BigDecimal.valueOf(100.00));
        payment.setCurrency("USD");
        payment.setStatus(status);
        payment.setProvider(PaymentProvider.MOCK);
        payment.setOrderId("ORDER-TEST");
        payment.setCustomerEmail("test@example.com");
        payment.setRefundedAmount(BigDecimal.ZERO);
        payment.setAttempts(1);
        payment.setMaxAttempts(3);
        payment.setCreatedAt(Instant.now());
        payment.setUpdatedAt(Instant.now());
        return payment;
    }
}
