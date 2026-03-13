package com.paymentgateway.service;

import com.paymentgateway.config.PaymentProperties;
import com.paymentgateway.domain.*;
import com.paymentgateway.dto.*;
import com.paymentgateway.exception.DuplicatePaymentException;
import com.paymentgateway.exception.PaymentNotFoundException;
import com.paymentgateway.exception.PaymentStateException;
import com.paymentgateway.provider.PaymentGatewayProvider;
import com.paymentgateway.provider.PaymentProviderException;
import com.paymentgateway.provider.ProviderPaymentResult;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.paymentgateway.repository.PaymentRepository;
import com.paymentgateway.repository.RefundRepository;
import com.paymentgateway.repository.WebhookEventRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final PaymentGatewayProvider provider;
    private final PaymentProperties props;
    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final WebhookEventRepository webhookEventRepository;

    // Micrometer metrics
    private final Counter paymentSuccessCounter;
    private final Counter paymentFailureCounter;
    private final Counter paymentDuplicateCounter;
    private final Timer paymentTimer;

    public PaymentService(PaymentGatewayProvider provider,
                          PaymentProperties props,
                          PaymentRepository paymentRepository,
                          RefundRepository refundRepository,
                          WebhookEventRepository webhookEventRepository,
                          MeterRegistry meterRegistry) {
        this.provider = provider;
        this.props = props;
        this.paymentRepository = paymentRepository;
        this.refundRepository = refundRepository;
        this.webhookEventRepository = webhookEventRepository;

        this.paymentSuccessCounter = Counter.builder("payment.success.total")
            .description("Total successful payments")
            .tag("provider", provider.providerName().name())
            .register(meterRegistry);

        this.paymentFailureCounter = Counter.builder("payment.failure.total")
            .description("Total failed payments")
            .tag("provider", provider.providerName().name())
            .register(meterRegistry);

        this.paymentDuplicateCounter = Counter.builder("payment.duplicate.total")
            .description("Idempotent duplicate payment requests")
            .register(meterRegistry);

        this.paymentTimer = Timer.builder("payment.duration")
            .description("Payment processing duration")
            .tag("provider", provider.providerName().name())
            .register(meterRegistry);
    }

    /**
     * Initiates a payment. Idempotent — if idempotencyKey already exists, returns the existing payment.
     */
    @Retryable(
        retryFor = PaymentProviderException.class,
        maxAttempts = 3,
        backoff = @Backoff(delay = 1000, multiplier = 2)
    )
    public PaymentResponse initiatePayment(PaymentRequest request) {
        // Idempotency check
        if (request.idempotencyKey() != null) {
            var existing = paymentRepository.findByIdempotencyKey(request.idempotencyKey());
            if (existing.isPresent()) {
                log.info("Duplicate payment request: idempotencyKey={}", request.idempotencyKey());
                paymentDuplicateCounter.increment();
                return PaymentResponse.from(existing.get());
            }
        }

        Payment payment = buildPayment(request);
        paymentRepository.save(payment);

        return paymentTimer.record(() -> {
            try {
                doProcess(payment, request);
                paymentSuccessCounter.increment();
                log.info("Payment created: id={} provider={} status={}", payment.getId(), payment.getProvider(), payment.getStatus());
            } catch (PaymentProviderException e) {
                paymentFailureCounter.increment();
                log.error("Payment failed: id={} reason={}", payment.getId(), e.getMessage());
                payment.setStatus(PaymentStatus.FAILED);
                payment.setFailureReason(e.getMessage());
                payment.setFailureCode(e.getProviderCode());
                payment.setFailedAt(Instant.now());
                paymentRepository.save(payment);
                throw e;
            }
            return PaymentResponse.from(payment);
        });
    }

    /**
     * Captures an authorized payment (used in manual capture flows).
     */
    public PaymentResponse capturePayment(String paymentId) {
        Payment payment = findPaymentById(paymentId);
        if (payment.getStatus() != PaymentStatus.AUTHORIZED) {
            throw new PaymentStateException("Payment must be AUTHORIZED to capture. Current: " + payment.getStatus());
        }
        payment.setStatus(PaymentStatus.CAPTURED);
        payment.setCapturedAt(Instant.now());
        paymentRepository.save(payment);
        log.info("Payment captured: id={}", paymentId);
        return PaymentResponse.from(payment);
    }

    /**
     * Cancels a pending/authorized payment.
     */
    public PaymentResponse cancelPayment(String paymentId) {
        Payment payment = findPaymentById(paymentId);
        if (!List.of(PaymentStatus.INITIATED, PaymentStatus.PENDING, PaymentStatus.AUTHORIZED).contains(payment.getStatus())) {
            throw new PaymentStateException("Payment cannot be cancelled in state: " + payment.getStatus());
        }
        payment.setStatus(PaymentStatus.CANCELLED);
        paymentRepository.save(payment);
        log.info("Payment cancelled: id={}", paymentId);
        return PaymentResponse.from(payment);
    }

    /**
     * Retries a failed payment.
     */
    public PaymentResponse retryPayment(String paymentId) {
        Payment payment = findPaymentById(paymentId);
        if (payment.getStatus() != PaymentStatus.FAILED) {
            throw new PaymentStateException("Only FAILED payments can be retried. Current: " + payment.getStatus());
        }
        if (payment.getAttempts() >= payment.getMaxAttempts()) {
            throw new PaymentStateException("Payment has exhausted max retry attempts: " + payment.getMaxAttempts());
        }

        payment.setStatus(PaymentStatus.INITIATED);
        payment.setFailureReason(null);
        payment.setFailureCode(null);
        paymentRepository.save(payment);

        // Rebuild request from stored payment
        PaymentRequest request = new PaymentRequest(
            payment.getAmount(), payment.getCurrency(),
            payment.getCustomerEmail(), payment.getCustomerName(), payment.getCustomerPhone(),
            payment.getDescription(), payment.getOrderId(),
            payment.getPaymentMethod(), null,
            payment.getReturnUrl(), payment.getCancelUrl()
        );

        try {
            doProcess(payment, request);
            paymentSuccessCounter.increment();
        } catch (PaymentProviderException e) {
            paymentFailureCounter.increment();
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailureReason(e.getMessage());
            payment.setFailureCode(e.getProviderCode());
            payment.setFailedAt(Instant.now());
            paymentRepository.save(payment);
            throw e;
        }

        return PaymentResponse.from(payment);
    }

    // ---- Queries ----

    @Transactional(readOnly = true)
    public PaymentDetailResponse getPaymentDetail(String paymentId) {
        Payment payment = findPaymentById(paymentId);
        List<RefundResponse> refunds = refundRepository.findByPaymentId(paymentId)
            .stream().map(RefundResponse::from).toList();
        return PaymentDetailResponse.from(payment, refunds);
    }

    @Transactional(readOnly = true)
    public Page<PaymentResponse> listPayments(Pageable pageable) {
        return paymentRepository.findAll(pageable).map(PaymentResponse::from);
    }

    @Transactional(readOnly = true)
    public Page<PaymentResponse> listByStatus(PaymentStatus status, Pageable pageable) {
        return paymentRepository.findByStatus(status, pageable).map(PaymentResponse::from);
    }

    @Transactional(readOnly = true)
    public Page<PaymentResponse> listByCustomer(String email, Pageable pageable) {
        return paymentRepository.findByCustomerEmail(email, pageable).map(PaymentResponse::from);
    }

    @Transactional(readOnly = true)
    public Page<PaymentResponse> listByOrder(String orderId, Pageable pageable) {
        return paymentRepository.findByOrderId(orderId, pageable).map(PaymentResponse::from);
    }

    @Transactional(readOnly = true)
    public PaymentStatsDto getStats() {
        Map<String, Long> byStatus = new LinkedHashMap<>();
        paymentRepository.countGroupedByStatus().forEach(row -> byStatus.put(row[0].toString(), (Long) row[1]));

        Map<String, Long> byProvider = new LinkedHashMap<>();
        paymentRepository.countGroupedByProvider().forEach(row -> byProvider.put(row[0].toString(), (Long) row[1]));

        BigDecimal successVolume = paymentRepository.sumAmountByStatus(PaymentStatus.COMPLETED);
        BigDecimal refundedVolume = paymentRepository.sumAmountByStatus(PaymentStatus.REFUNDED);
        long todayCount = paymentRepository.countSince(Instant.now().minus(1, ChronoUnit.DAYS));
        long pendingWebhooks = webhookEventRepository.countByProcessed(false);

        return new PaymentStatsDto(
            paymentRepository.count(),
            todayCount,
            successVolume,
            refundedVolume,
            byStatus,
            byProvider,
            pendingWebhooks
        );
    }

    // ---- Internal helpers ----

    private void doProcess(Payment payment, PaymentRequest request) {
        payment.setStatus(PaymentStatus.PROCESSING);
        payment.setAttempts(payment.getAttempts() + 1);
        paymentRepository.save(payment);

        ProviderPaymentResult result = provider.createPayment(request);

        payment.setProviderPaymentId(result.providerPaymentId());
        payment.setClientSecret(result.clientSecret());
        payment.setApprovalUrl(result.approvalUrl());
        payment.setStatus(result.status());

        if (result.status() == PaymentStatus.COMPLETED || result.status() == PaymentStatus.CAPTURED) {
            payment.setCapturedAt(Instant.now());
            payment.setCompletedAt(Instant.now());
        }

        paymentRepository.save(payment);
    }

    private Payment buildPayment(PaymentRequest request) {
        Payment payment = new Payment();
        payment.setAmount(request.amount());
        payment.setCurrency(request.currency().toUpperCase());
        payment.setProvider(provider.providerName());
        payment.setPaymentMethod(request.paymentMethod());
        payment.setIdempotencyKey(request.idempotencyKey());
        payment.setOrderId(request.orderId());
        payment.setCustomerEmail(request.customerEmail());
        payment.setCustomerName(request.customerName());
        payment.setCustomerPhone(request.customerPhone());
        payment.setDescription(request.description());
        payment.setReturnUrl(request.returnUrl());
        payment.setCancelUrl(request.cancelUrl());
        payment.setMaxAttempts(props.getMaxRetryAttempts());
        payment.setExpiresAt(Instant.now().plus(props.getPaymentTimeoutMinutes(), ChronoUnit.MINUTES));
        return payment;
    }

    Payment findPaymentById(String id) {
        return paymentRepository.findById(id)
            .orElseThrow(() -> new PaymentNotFoundException("Payment not found: " + id));
    }
}
