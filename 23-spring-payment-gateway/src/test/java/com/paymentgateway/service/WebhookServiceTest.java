package com.paymentgateway.service;

import com.paymentgateway.config.PaymentProperties;
import com.paymentgateway.domain.PaymentProvider;
import com.paymentgateway.dto.WebhookPayload;
import com.paymentgateway.provider.PaymentGatewayProvider;
import com.paymentgateway.repository.PaymentRepository;
import com.paymentgateway.repository.WebhookEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import com.paymentgateway.domain.WebhookEvent;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("WebhookService Tests")
class WebhookServiceTest {

    @Mock private PaymentGatewayProvider provider;
    @Mock private WebhookEventRepository webhookEventRepository;
    @Mock private PaymentRepository paymentRepository;

    private WebhookService webhookService;
    private PaymentProperties props;

    @BeforeEach
    void setUp() {
        props = new PaymentProperties();
        props.setProvider(PaymentProvider.MOCK);
        props.setStripeWebhookSecret("stripe_webhook_secret");
        props.setWebhookRetryAttempts(3);

        when(provider.providerName()).thenReturn(PaymentProvider.MOCK);
        when(webhookEventRepository.save(any(WebhookEvent.class))).thenAnswer(inv -> inv.getArgument(0));
        when(paymentRepository.findByProviderPaymentId(any())).thenReturn(Optional.empty());

        webhookService = new WebhookService(provider, props, webhookEventRepository, paymentRepository);
    }

    @Test
    @DisplayName("process deduplicates webhook by providerEventId")
    void process_duplicateWebhook_returnsTrue() {
        when(webhookEventRepository.existsByProviderEventId("evt-001")).thenReturn(true);

        WebhookPayload payload = new WebhookPayload("{}", null, "payment_intent.succeeded", "evt-001");
        boolean result = webhookService.process(payload, PaymentProvider.MOCK);

        assertThat(result).isTrue();
        verify(webhookEventRepository, never()).save(any());
    }

    @Test
    @DisplayName("process saves webhook event and marks processed for mock provider")
    void process_mockProvider_processed() {
        when(webhookEventRepository.existsByProviderEventId(any())).thenReturn(false);
        when(provider.verifyWebhookSignature(any(), any(), any())).thenReturn(true);

        WebhookPayload payload = new WebhookPayload("{\"type\":\"test\"}", null, "payment.created", "evt-002");
        boolean result = webhookService.process(payload, PaymentProvider.MOCK);

        assertThat(result).isTrue();
        verify(webhookEventRepository, atLeastOnce()).save(any(WebhookEvent.class));
    }

    @Test
    @DisplayName("process rejects webhook with invalid Stripe signature")
    void process_invalidStripeSignature_returnsFalse() {
        when(webhookEventRepository.existsByProviderEventId(any())).thenReturn(false);
        when(provider.verifyWebhookSignature(any(), any(), any())).thenReturn(false);

        WebhookPayload payload = new WebhookPayload("{}", "bad-sig", "payment_intent.succeeded", "evt-003");
        boolean result = webhookService.process(payload, PaymentProvider.STRIPE);

        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("process handles null eventType gracefully")
    void process_nullEventType_handledGracefully() {
        when(webhookEventRepository.existsByProviderEventId(any())).thenReturn(false);

        WebhookPayload payload = new WebhookPayload("{}", null, null, null);
        // Should not throw
        webhookService.process(payload, PaymentProvider.MOCK);
        verify(webhookEventRepository, atLeastOnce()).save(any(WebhookEvent.class));
    }

    @Test
    @DisplayName("process stripe payment_intent.succeeded event")
    void process_stripeSucceeded_processedSuccessfully() {
        props.setStripeWebhookSecret(null); // Skip signature check
        when(webhookEventRepository.existsByProviderEventId(any())).thenReturn(false);

        WebhookPayload payload = new WebhookPayload(
            "{\"type\":\"payment_intent.succeeded\",\"data\":{\"object\":{\"id\":\"pi_test\"}}}",
            null, "payment_intent.succeeded", "evt-stripe-001"
        );
        boolean result = webhookService.process(payload, PaymentProvider.STRIPE);
        assertThat(result).isTrue();
    }
}
