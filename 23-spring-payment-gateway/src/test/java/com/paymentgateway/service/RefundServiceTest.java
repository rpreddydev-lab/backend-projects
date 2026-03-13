package com.paymentgateway.service;

import com.paymentgateway.domain.*;
import com.paymentgateway.dto.RefundRequest;
import com.paymentgateway.dto.RefundResponse;
import com.paymentgateway.exception.PaymentNotFoundException;
import com.paymentgateway.exception.PaymentStateException;
import com.paymentgateway.exception.RefundAmountExceededException;
import com.paymentgateway.provider.PaymentGatewayProvider;
import com.paymentgateway.repository.PaymentRepository;
import com.paymentgateway.repository.RefundRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("RefundService Tests")
class RefundServiceTest {

    @Mock private PaymentGatewayProvider provider;
    @Mock private PaymentRepository paymentRepository;
    @Mock private RefundRepository refundRepository;

    private RefundService refundService;

    @BeforeEach
    void setUp() {
        when(refundRepository.save(any(Refund.class))).thenAnswer(inv -> inv.getArgument(0));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));
        refundService = new RefundService(provider, paymentRepository, refundRepository);
    }

    @Test
    @DisplayName("refund succeeds for COMPLETED payment with valid amount")
    void refund_success() {
        Payment payment = buildPayment("pay-001", PaymentStatus.COMPLETED, BigDecimal.valueOf(100.00));
        payment.setProviderPaymentId("MOCK-PI-ABC");
        when(paymentRepository.findById("pay-001")).thenReturn(Optional.of(payment));
        when(provider.refund(any(), any(), any(), any())).thenReturn("MOCK-RE-XYZ");

        RefundResponse response = refundService.refund(
            new RefundRequest("pay-001", BigDecimal.valueOf(50.00), "Customer request")
        );

        assertThat(response).isNotNull();
        assertThat(response.status()).isEqualTo(RefundStatus.SUCCEEDED);
        assertThat(response.providerRefundId()).isEqualTo("MOCK-RE-XYZ");
        assertThat(response.amount()).isEqualByComparingTo(BigDecimal.valueOf(50.00));
    }

    @Test
    @DisplayName("full refund updates payment status to REFUNDED")
    void refund_full_updatesPaymentStatusToRefunded() {
        Payment payment = buildPayment("pay-002", PaymentStatus.COMPLETED, BigDecimal.valueOf(100.00));
        payment.setProviderPaymentId("MOCK-PI-DEF");
        when(paymentRepository.findById("pay-002")).thenReturn(Optional.of(payment));
        when(provider.refund(any(), any(), any(), any())).thenReturn("MOCK-RE-FULL");

        refundService.refund(new RefundRequest("pay-002", BigDecimal.valueOf(100.00), "Full refund"));

        verify(paymentRepository).save(argThat(p -> p.getStatus() == PaymentStatus.REFUNDED));
    }

    @Test
    @DisplayName("partial refund updates payment status to PARTIALLY_REFUNDED")
    void refund_partial_updatesStatusToPartiallyRefunded() {
        Payment payment = buildPayment("pay-003", PaymentStatus.COMPLETED, BigDecimal.valueOf(200.00));
        payment.setProviderPaymentId("MOCK-PI-GHI");
        when(paymentRepository.findById("pay-003")).thenReturn(Optional.of(payment));
        when(provider.refund(any(), any(), any(), any())).thenReturn("MOCK-RE-PART");

        refundService.refund(new RefundRequest("pay-003", BigDecimal.valueOf(50.00), "Partial"));

        verify(paymentRepository).save(argThat(p -> p.getStatus() == PaymentStatus.PARTIALLY_REFUNDED));
    }

    @Test
    @DisplayName("refund throws PaymentNotFoundException for unknown payment")
    void refund_unknownPayment_throws() {
        when(paymentRepository.findById("unknown")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> refundService.refund(
            new RefundRequest("unknown", BigDecimal.ONE, "test")
        )).isInstanceOf(PaymentNotFoundException.class);
    }

    @Test
    @DisplayName("refund throws PaymentStateException for non-eligible payment")
    void refund_nonEligibleStatus_throws() {
        Payment payment = buildPayment("pay-004", PaymentStatus.PENDING, BigDecimal.valueOf(100.00));
        when(paymentRepository.findById("pay-004")).thenReturn(Optional.of(payment));

        assertThatThrownBy(() -> refundService.refund(
            new RefundRequest("pay-004", BigDecimal.valueOf(50.00), "test")
        )).isInstanceOf(PaymentStateException.class);
    }

    @Test
    @DisplayName("refund throws RefundAmountExceededException when amount exceeds available")
    void refund_amountExceeded_throws() {
        Payment payment = buildPayment("pay-005", PaymentStatus.COMPLETED, BigDecimal.valueOf(100.00));
        payment.setRefundedAmount(BigDecimal.valueOf(80.00)); // only 20 available
        when(paymentRepository.findById("pay-005")).thenReturn(Optional.of(payment));

        assertThatThrownBy(() -> refundService.refund(
            new RefundRequest("pay-005", BigDecimal.valueOf(50.00), "test")
        )).isInstanceOf(RefundAmountExceededException.class);
    }

    @Test
    @DisplayName("getRefund throws PaymentNotFoundException for unknown refund")
    void getRefund_notFound_throws() {
        when(refundRepository.findById("unknown-refund")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> refundService.getRefund("unknown-refund"))
            .isInstanceOf(PaymentNotFoundException.class);
    }

    // ---- Helpers ----

    private Payment buildPayment(String id, PaymentStatus status, BigDecimal amount) {
        Payment payment = new Payment();
        payment.setId(id);
        payment.setAmount(amount);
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
