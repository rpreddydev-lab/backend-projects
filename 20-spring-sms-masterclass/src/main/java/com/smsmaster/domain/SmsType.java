package com.smsmaster.domain;

/**
 * Classification of the outbound SMS message.
 */
public enum SmsType {
    /** Plain transactional text message. */
    TRANSACTIONAL,
    /** One-time password / verification code. */
    OTP,
    /** Promotional / marketing message. */
    PROMOTIONAL,
    /** Bulk campaign message. */
    BULK,
    /** Delivery-receipt / status update. */
    NOTIFICATION,
    /** Two-factor authentication code. */
    TWO_FACTOR_AUTH
}
