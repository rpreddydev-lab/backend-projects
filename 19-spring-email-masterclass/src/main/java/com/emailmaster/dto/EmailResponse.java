package com.emailmaster.dto;

import com.emailmaster.domain.EmailStatus;
import com.emailmaster.domain.EmailType;

import java.time.Instant;

/**
 * Returned after any send operation (synchronous or async).
 */
public record EmailResponse(
    String id,
    String recipient,
    String subject,
    EmailType emailType,
    EmailStatus status,
    String correlationId,
    String message,
    Instant queuedAt
) {
    public static EmailResponse accepted(String id, String to, String subject,
                                          EmailType type, String correlationId) {
        return new EmailResponse(id, to, subject, type, EmailStatus.PENDING,
            correlationId, "Email queued for delivery", Instant.now());
    }

    public static EmailResponse sent(String id, String to, String subject,
                                      EmailType type, String correlationId) {
        return new EmailResponse(id, to, subject, type, EmailStatus.SENT,
            correlationId, "Email sent successfully", Instant.now());
    }
}
