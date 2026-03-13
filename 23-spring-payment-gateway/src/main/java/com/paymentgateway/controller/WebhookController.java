package com.paymentgateway.controller;

import com.paymentgateway.domain.PaymentProvider;
import com.paymentgateway.dto.WebhookPayload;
import com.paymentgateway.service.WebhookService;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Receives raw webhook payloads from each provider.
 * Each provider has its own endpoint to allow provider-specific header extraction.
 */
@RestController
@RequestMapping("/api/webhooks")
public class WebhookController {

    private static final Logger log = LoggerFactory.getLogger(WebhookController.class);

    private final WebhookService webhookService;

    public WebhookController(WebhookService webhookService) {
        this.webhookService = webhookService;
    }

    /** Stripe webhook — signature in Stripe-Signature header */
    @PostMapping("/stripe")
    public ResponseEntity<Map<String, String>> stripeWebhook(
            HttpServletRequest request,
            @RequestHeader(value = "Stripe-Signature", required = false) String signature,
            @RequestHeader(value = "Stripe-Event-Type", required = false) String eventType) throws IOException {

        String rawBody = new String(request.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        log.info("Stripe webhook received: eventType={}", eventType);

        WebhookPayload payload = new WebhookPayload(rawBody, signature, eventType, null);
        boolean processed = webhookService.process(payload, PaymentProvider.STRIPE);
        return processed
            ? ResponseEntity.ok(Map.of("status", "processed"))
            : ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(Map.of("status", "rejected"));
    }

    /** PayPal webhook — event type and ID in headers or body */
    @PostMapping("/paypal")
    public ResponseEntity<Map<String, String>> paypalWebhook(
            HttpServletRequest request,
            @RequestHeader(value = "PAYPAL-TRANSMISSION-SIG", required = false) String signature,
            @RequestHeader(value = "PAYPAL-EVENT-TYPE", required = false) String eventType) throws IOException {

        String rawBody = new String(request.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        log.info("PayPal webhook received: eventType={}", eventType);

        WebhookPayload payload = new WebhookPayload(rawBody, signature, eventType, null);
        boolean processed = webhookService.process(payload, PaymentProvider.PAYPAL);
        return processed
            ? ResponseEntity.ok(Map.of("status", "processed"))
            : ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(Map.of("status", "rejected"));
    }

    /** Razorpay webhook — signature in X-Razorpay-Signature header */
    @PostMapping("/razorpay")
    public ResponseEntity<Map<String, String>> razorpayWebhook(
            HttpServletRequest request,
            @RequestHeader(value = "X-Razorpay-Signature", required = false) String signature,
            @RequestHeader(value = "X-Razorpay-Event", required = false) String eventType) throws IOException {

        String rawBody = new String(request.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        log.info("Razorpay webhook received: eventType={}", eventType);

        WebhookPayload payload = new WebhookPayload(rawBody, signature, eventType, null);
        boolean processed = webhookService.process(payload, PaymentProvider.RAZORPAY);
        return processed
            ? ResponseEntity.ok(Map.of("status", "processed"))
            : ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(Map.of("status", "rejected"));
    }
}
