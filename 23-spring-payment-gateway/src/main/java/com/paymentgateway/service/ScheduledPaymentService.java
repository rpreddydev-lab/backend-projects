package com.paymentgateway.service;

import com.paymentgateway.config.PaymentProperties;
import com.paymentgateway.domain.Payment;
import com.paymentgateway.domain.PaymentStatus;
import com.paymentgateway.dto.PaymentRequest;
import com.paymentgateway.repository.PaymentRepository;
import com.paymentgateway.provider.PaymentGatewayProvider;
import com.paymentgateway.provider.PaymentProviderException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Scheduled jobs for:
 * 1. Retrying failed payments
 * 2. Marking stale PROCESSING payments as FAILED
 * 3. Expiring old PENDING/INITIATED payments
 * 4. Reconciling completed payments with the provider
 * 5. Retrying unprocessed webhook events
 */
@Service
public class ScheduledPaymentService {

    private static final Logger log = LoggerFactory.getLogger(ScheduledPaymentService.class);

    private final PaymentRepository paymentRepository;
    private final PaymentGatewayProvider provider;
    private final PaymentProperties props;
    private final WebhookService webhookService;

    public ScheduledPaymentService(PaymentRepository paymentRepository,
                                   PaymentGatewayProvider provider,
                                   PaymentProperties props,
                                   WebhookService webhookService) {
        this.paymentRepository = paymentRepository;
        this.provider = provider;
        this.props = props;
        this.webhookService = webhookService;
    }

    /** Retry FAILED payments every 5 minutes (initial delay 2 min). */
    @Scheduled(fixedDelayString = "${app.payment.retry-delay-minutes:5}000", initialDelay = 120_000)
    @Transactional
    public void retryFailedPayments() {
        List<Payment> retryable = paymentRepository.findRetryablePayments();
        if (retryable.isEmpty()) return;
        log.info("[SCHEDULER] Retrying {} failed payment(s)", retryable.size());

        for (Payment payment : retryable) {
            try {
                payment.setStatus(PaymentStatus.PROCESSING);
                payment.setAttempts(payment.getAttempts() + 1);
                paymentRepository.save(payment);

                PaymentRequest req = new PaymentRequest(
                    payment.getAmount(), payment.getCurrency(),
                    payment.getCustomerEmail(), payment.getCustomerName(), payment.getCustomerPhone(),
                    payment.getDescription(), payment.getOrderId(),
                    payment.getPaymentMethod(), null,
                    payment.getReturnUrl(), payment.getCancelUrl()
                );

                var result = provider.createPayment(req);
                payment.setProviderPaymentId(result.providerPaymentId());
                payment.setClientSecret(result.clientSecret());
                payment.setStatus(result.status());
                paymentRepository.save(payment);
                log.info("[SCHEDULER] Retry succeeded: paymentId={}", payment.getId());

            } catch (PaymentProviderException e) {
                log.warn("[SCHEDULER] Retry failed: paymentId={} reason={}", payment.getId(), e.getMessage());
                payment.setStatus(PaymentStatus.FAILED);
                payment.setFailureReason(e.getMessage());
                payment.setFailedAt(Instant.now());
                paymentRepository.save(payment);
            }
        }
    }

    /** Mark payments stuck in PROCESSING for > 15 minutes as FAILED. */
    @Scheduled(cron = "0 */15 * * * *")
    @Transactional
    public void markStaleProcessingAsFailed() {
        Instant threshold = Instant.now().minus(15, ChronoUnit.MINUTES);
        List<Payment> stale = paymentRepository.findStaleProcessingPayments(threshold);
        if (stale.isEmpty()) return;
        log.warn("[SCHEDULER] Marking {} stale PROCESSING payment(s) as FAILED", stale.size());

        for (Payment payment : stale) {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailureReason("Payment timed out in PROCESSING state");
            payment.setFailedAt(Instant.now());
            paymentRepository.save(payment);
        }
    }

    /** Expire INITIATED/PENDING payments older than configured timeout. */
    @Scheduled(cron = "0 */30 * * * *")
    @Transactional
    public void expireOldPendingPayments() {
        Instant threshold = Instant.now().minus(props.getPaymentTimeoutMinutes(), ChronoUnit.MINUTES);
        List<Payment> expired = paymentRepository.findExpiredPayments(threshold);
        if (expired.isEmpty()) return;
        log.info("[SCHEDULER] Expiring {} pending payment(s)", expired.size());

        for (Payment payment : expired) {
            payment.setStatus(PaymentStatus.EXPIRED);
            payment.setFailureReason("Payment expired without completion");
            paymentRepository.save(payment);
        }
    }

    /** Reconcile with provider by syncing status for PROCESSING payments — runs daily at 02:00. */
    @Scheduled(cron = "0 0 2 * * *")
    @Transactional
    public void reconcileProcessingPayments() {
        Instant threshold = Instant.now().minus(1, ChronoUnit.HOURS);
        List<Payment> stale = paymentRepository.findStaleProcessingPayments(threshold);
        if (stale.isEmpty()) return;
        log.info("[SCHEDULER] Reconciling {} processing payment(s) with provider", stale.size());

        for (Payment payment : stale) {
            if (payment.getProviderPaymentId() == null) continue;
            try {
                var status = provider.getPaymentStatus(payment.getProviderPaymentId());
                payment.setStatus(status.status());
                paymentRepository.save(payment);
                log.info("[SCHEDULER] Reconciled: paymentId={} status={}", payment.getId(), status.status());
            } catch (Exception e) {
                log.error("[SCHEDULER] Reconcile failed: paymentId={} error={}", payment.getId(), e.getMessage());
            }
        }
    }

    /** Retry unprocessed webhook events every 10 minutes. */
    @Scheduled(cron = "0 */10 * * * *")
    public void retryPendingWebhooks() {
        webhookService.retryUnprocessedWebhooks();
    }
}
