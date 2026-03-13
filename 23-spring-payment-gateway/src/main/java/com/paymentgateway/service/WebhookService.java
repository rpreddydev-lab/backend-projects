package com.paymentgateway.service;

import com.paymentgateway.config.PaymentProperties;
import com.paymentgateway.domain.*;
import com.paymentgateway.dto.WebhookPayload;
import com.paymentgateway.provider.PaymentGatewayProvider;
import com.paymentgateway.repository.PaymentRepository;
import com.paymentgateway.repository.WebhookEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Handles incoming webhooks from payment providers:
 * - persists raw event
 * - verifies signature
 * - processes event (updates payment state)
 * - deduplicates by providerEventId
 */
@Service
@Transactional
public class WebhookService {

    private static final Logger log = LoggerFactory.getLogger(WebhookService.class);

    private final PaymentGatewayProvider provider;
    private final PaymentProperties props;
    private final WebhookEventRepository webhookEventRepository;
    private final PaymentRepository paymentRepository;

    public WebhookService(PaymentGatewayProvider provider,
                          PaymentProperties props,
                          WebhookEventRepository webhookEventRepository,
                          PaymentRepository paymentRepository) {
        this.provider = provider;
        this.props = props;
        this.webhookEventRepository = webhookEventRepository;
        this.paymentRepository = paymentRepository;
    }

    /**
     * Processes an incoming webhook. Returns true if processed successfully.
     */
    public boolean process(WebhookPayload payload, PaymentProvider providerEnum) {
        // Deduplication
        if (payload.providerEventId() != null &&
            webhookEventRepository.existsByProviderEventId(payload.providerEventId())) {
            log.info("Duplicate webhook ignored: eventId={}", payload.providerEventId());
            return true;
        }

        WebhookEvent event = new WebhookEvent();
        event.setProvider(providerEnum);
        event.setProviderEventId(payload.providerEventId());
        event.setEventType(payload.eventType() != null ? payload.eventType() : "UNKNOWN");
        event.setRawPayload(payload.rawBody());
        event.setSignature(payload.signature());
        webhookEventRepository.save(event);

        // Signature verification
        String secret = getWebhookSecret(providerEnum);
        boolean valid = (secret != null && payload.signature() != null)
            && provider.verifyWebhookSignature(payload.rawBody(), payload.signature(), secret);
        event.setSignatureValid(valid);

        if (!valid && secret != null) {
            log.warn("Webhook signature invalid: eventId={} provider={}", event.getId(), providerEnum);
            event.setProcessingError("Invalid signature");
            webhookEventRepository.save(event);
            return false;
        }

        // Handle event
        try {
            event.setProcessingAttempts(event.getProcessingAttempts() + 1);
            handleEvent(event);
            event.setProcessed(true);
            event.setProcessedAt(Instant.now());
        } catch (Exception e) {
            log.error("Webhook processing error: eventId={} type={} error={}",
                event.getId(), event.getEventType(), e.getMessage());
            event.setProcessingError(e.getMessage());
        }

        webhookEventRepository.save(event);
        return event.isProcessed();
    }

    // ---- Private helpers ----

    private void handleEvent(WebhookEvent event) {
        String type = event.getEventType();
        log.info("Processing webhook: eventId={} type={} provider={}", event.getId(), type, event.getProvider());

        switch (event.getProvider()) {
            case STRIPE -> handleStripeEvent(event);
            case PAYPAL -> handlePayPalEvent(event);
            case RAZORPAY -> handleRazorpayEvent(event);
            case MOCK -> log.debug("[MOCK] Webhook event type={}", type);
        }
    }

    private void handleStripeEvent(WebhookEvent event) {
        // Extract providerPaymentId from event type and payload
        // Simplified — in production parse the JSON properly
        String type = event.getEventType();
        if (type.startsWith("payment_intent.")) {
            updatePaymentStatusFromWebhook(event, mapStripeEventToStatus(type));
        } else if (type.startsWith("charge.refund")) {
            log.info("Stripe refund webhook received: {}", type);
        }
    }

    private void handlePayPalEvent(WebhookEvent event) {
        String type = event.getEventType();
        if (type.contains("PAYMENT.CAPTURE.COMPLETED")) {
            updatePaymentStatusFromWebhook(event, PaymentStatus.COMPLETED);
        } else if (type.contains("PAYMENT.CAPTURE.DENIED") || type.contains("PAYMENT.CAPTURE.DECLINED")) {
            updatePaymentStatusFromWebhook(event, PaymentStatus.FAILED);
        } else if (type.contains("PAYMENT.CAPTURE.REFUNDED")) {
            log.info("PayPal refund webhook received: {}", type);
        }
    }

    private void handleRazorpayEvent(WebhookEvent event) {
        String type = event.getEventType();
        if (type.equals("payment.captured")) {
            updatePaymentStatusFromWebhook(event, PaymentStatus.CAPTURED);
        } else if (type.equals("payment.failed")) {
            updatePaymentStatusFromWebhook(event, PaymentStatus.FAILED);
        } else if (type.equals("refund.created") || type.equals("refund.processed")) {
            log.info("Razorpay refund webhook received: {}", type);
        }
    }

    private void updatePaymentStatusFromWebhook(WebhookEvent event, PaymentStatus newStatus) {
        if (newStatus == null) return;

        // Find payment by providerEventId embedded in payload (simplified lookup)
        paymentRepository.findByProviderPaymentId(event.getProviderEventId() != null
                ? event.getProviderEventId() : "")
            .ifPresentOrElse(payment -> {
                payment.setStatus(newStatus);
                if (newStatus == PaymentStatus.COMPLETED) payment.setCompletedAt(Instant.now());
                if (newStatus == PaymentStatus.FAILED) payment.setFailedAt(Instant.now());
                event.setPaymentId(payment.getId());
                paymentRepository.save(payment);
                log.info("Payment status updated via webhook: paymentId={} status={}", payment.getId(), newStatus);
            }, () -> log.warn("No payment found for webhook event: {}", event.getId()));
    }

    private PaymentStatus mapStripeEventToStatus(String eventType) {
        return switch (eventType) {
            case "payment_intent.succeeded" -> PaymentStatus.COMPLETED;
            case "payment_intent.payment_failed" -> PaymentStatus.FAILED;
            case "payment_intent.canceled" -> PaymentStatus.CANCELLED;
            case "payment_intent.amount_capturable_updated" -> PaymentStatus.AUTHORIZED;
            case "payment_intent.processing" -> PaymentStatus.PROCESSING;
            default -> null;
        };
    }

    private String getWebhookSecret(PaymentProvider providerEnum) {
        return switch (providerEnum) {
            case STRIPE -> props.getStripeWebhookSecret();
            case RAZORPAY -> props.getRazorpayWebhookSecret();
            case PAYPAL, MOCK -> null;
        };
    }

    /** Re-process unprocessed webhook events (called by scheduler). */
    public void retryUnprocessedWebhooks() {
        List<WebhookEvent> pending = webhookEventRepository.findUnprocessed(props.getWebhookRetryAttempts());
        if (pending.isEmpty()) return;
        log.info("Retrying {} unprocessed webhook events", pending.size());
        for (WebhookEvent event : pending) {
            try {
                event.setProcessingAttempts(event.getProcessingAttempts() + 1);
                handleEvent(event);
                event.setProcessed(true);
                event.setProcessedAt(Instant.now());
            } catch (Exception e) {
                event.setProcessingError(e.getMessage());
                log.error("Webhook retry failed: eventId={} error={}", event.getId(), e.getMessage());
            }
            webhookEventRepository.save(event);
        }
    }
}
