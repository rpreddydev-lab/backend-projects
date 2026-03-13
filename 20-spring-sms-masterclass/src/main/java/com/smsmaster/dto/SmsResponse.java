package com.smsmaster.dto;

import com.smsmaster.domain.SmsProvider;
import com.smsmaster.domain.SmsStatus;
import com.smsmaster.domain.SmsType;

import java.time.Instant;

/**
 * Returned after any send operation.
 */
public record SmsResponse(
    String id,
    String toNumber,
    String body,
    SmsType smsType,
    SmsStatus status,
    SmsProvider provider,
    String providerMessageId,
    String correlationId,
    String message,
    Instant queuedAt
) {
    public static SmsResponse accepted(String id, String to, String body,
                                        SmsType type, SmsProvider provider,
                                        String correlationId) {
        return new SmsResponse(id, to, body, type, SmsStatus.PENDING, provider,
            null, correlationId, "SMS queued for delivery", Instant.now());
    }

    public static SmsResponse sent(String id, String to, String body,
                                    SmsType type, SmsProvider provider,
                                    String providerMessageId, String correlationId) {
        return new SmsResponse(id, to, body, type, SmsStatus.SENT, provider,
            providerMessageId, correlationId, "SMS sent successfully", Instant.now());
    }
}
