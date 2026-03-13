package com.emailmaster.domain;

/**
 * Lifecycle states of an outbound email record.
 */
public enum EmailStatus {
    /** Persisted but not yet dispatched. */
    PENDING,
    /** Currently being sent (in-flight). */
    SENDING,
    /** Successfully delivered to the SMTP relay. */
    SENT,
    /** Last send attempt failed; eligible for retry. */
    FAILED,
    /** Exhausted all retry attempts — will not be retried automatically. */
    PERMANENTLY_FAILED,
    /** Cancelled by user or system before dispatch. */
    CANCELLED
}
