package com.paymentgateway.provider;

/**
 * Thrown when a payment provider call fails.
 */
public class PaymentProviderException extends RuntimeException {

    private final String providerCode;

    public PaymentProviderException(String message) {
        super(message);
        this.providerCode = null;
    }

    public PaymentProviderException(String message, String providerCode) {
        super(message);
        this.providerCode = providerCode;
    }

    public PaymentProviderException(String message, Throwable cause) {
        super(message, cause);
        this.providerCode = null;
    }

    public PaymentProviderException(String message, String providerCode, Throwable cause) {
        super(message, cause);
        this.providerCode = providerCode;
    }

    public String getProviderCode() {
        return providerCode;
    }
}
