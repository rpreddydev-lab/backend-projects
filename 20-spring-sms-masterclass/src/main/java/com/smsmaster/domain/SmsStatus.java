package com.smsmaster.domain;

/**
 * Lifecycle states of an outbound SMS.
 */
public enum SmsStatus {
    /** Created, not yet dispatched. */
    PENDING,
    /** Currently being sent to the provider. */
    SENDING,
    /** Accepted by the provider (provider-side delivery pending). */
    SENT,
    /** Confirmed delivered to the handset (DLR received). */
    DELIVERED,
    /** Failed — still eligible for retry. */
    FAILED,
    /** All retry attempts exhausted. */
    PERMANENTLY_FAILED,
    /** Manually cancelled. */
    CANCELLED
}
