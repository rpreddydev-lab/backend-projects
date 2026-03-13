package com.emailmaster.dto;

import com.emailmaster.domain.EmailStatus;
import com.emailmaster.domain.EmailType;

import java.time.Instant;

/**
 * Full status view of a tracked email — returned from GET /api/emails/{id}.
 */
public record EmailStatusDto(
    String id,
    String recipient,
    String ccList,
    String subject,
    EmailType emailType,
    EmailStatus status,
    int attempts,
    int maxAttempts,
    Instant lastAttemptedAt,
    Instant sentAt,
    String failureReason,
    String templateName,
    String correlationId,
    boolean hasAttachments,
    Instant createdAt,
    Instant updatedAt
) {}
