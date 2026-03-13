package com.smsmaster.provider;

/**
 * Thrown by {@link SmsSenderProvider} implementations when the underlying
 * provider call fails.
 */
public class SmsSendProviderException extends RuntimeException {
    public SmsSendProviderException(String message) {
        super(message);
    }

    public SmsSendProviderException(String message, Throwable cause) {
        super(message, cause);
    }
}
