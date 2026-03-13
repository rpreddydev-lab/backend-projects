package com.paymentgateway.dto;

/**
 * Incoming webhook payload wrapper — the raw body string plus provider-specific
 * headers (signature, event type, etc.).
 */
public record WebhookPayload(
    String rawBody,
    String signature,
    String eventType,
    String providerEventId
) {}
