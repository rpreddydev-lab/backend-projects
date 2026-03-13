package com.smsmaster.dto;

import com.smsmaster.domain.SmsProvider;
import com.smsmaster.domain.SmsStatus;
import com.smsmaster.domain.SmsType;

import java.time.Instant;

/**
 * Full status view of a single SMS record.
 */
public record SmsStatusDto(
    String id,
    String toNumber,
    String fromNumber,
    String body,
    SmsType smsType,
    SmsStatus status,
    SmsProvider provider,
    String providerMessageId,
    int attempts,
    int maxAttempts,
    Instant lastAttemptedAt,
    Instant sentAt,
    Instant deliveredAt,
    String failureReason,
    String correlationId,
    Instant createdAt,
    Instant updatedAt
) {}
