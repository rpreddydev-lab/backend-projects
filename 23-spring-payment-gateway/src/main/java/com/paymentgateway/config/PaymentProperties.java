package com.paymentgateway.config;

import com.paymentgateway.domain.PaymentProvider;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties(prefix = "app.payment")
@Validated
public class PaymentProperties {

    /** Active provider */
    @NotNull
    private PaymentProvider provider = PaymentProvider.MOCK;

    // ---- Stripe ----
    private String stripeSecretKey;
    private String stripePublishableKey;
    private String stripeWebhookSecret;

    // ---- PayPal ----
    private String paypalClientId;
    private String paypalClientSecret;
    private String paypalMode = "sandbox"; // sandbox | live

    // ---- Razorpay ----
    private String razorpayKeyId;
    private String razorpayKeySecret;
    private String razorpayWebhookSecret;

    // ---- Retry ----
    @Min(1)
    private int maxRetryAttempts = 3;

    @Min(1)
    private int retryDelayMinutes = 5;

    // ---- Async ----
    @Min(1)
    private int asyncPoolSize = 10;

    // ---- Timeout ----
    @Min(1)
    private int paymentTimeoutMinutes = 30;

    // ---- Idempotency ----
    private int idempotencyCacheTtlMinutes = 60;

    // ---- Webhook ----
    private int webhookRetryAttempts = 3;

    // Getters & Setters

    public PaymentProvider getProvider() { return provider; }
    public void setProvider(PaymentProvider provider) { this.provider = provider; }

    public String getStripeSecretKey() { return stripeSecretKey; }
    public void setStripeSecretKey(String stripeSecretKey) { this.stripeSecretKey = stripeSecretKey; }

    public String getStripePublishableKey() { return stripePublishableKey; }
    public void setStripePublishableKey(String stripePublishableKey) { this.stripePublishableKey = stripePublishableKey; }

    public String getStripeWebhookSecret() { return stripeWebhookSecret; }
    public void setStripeWebhookSecret(String stripeWebhookSecret) { this.stripeWebhookSecret = stripeWebhookSecret; }

    public String getPaypalClientId() { return paypalClientId; }
    public void setPaypalClientId(String paypalClientId) { this.paypalClientId = paypalClientId; }

    public String getPaypalClientSecret() { return paypalClientSecret; }
    public void setPaypalClientSecret(String paypalClientSecret) { this.paypalClientSecret = paypalClientSecret; }

    public String getPaypalMode() { return paypalMode; }
    public void setPaypalMode(String paypalMode) { this.paypalMode = paypalMode; }

    public String getRazorpayKeyId() { return razorpayKeyId; }
    public void setRazorpayKeyId(String razorpayKeyId) { this.razorpayKeyId = razorpayKeyId; }

    public String getRazorpayKeySecret() { return razorpayKeySecret; }
    public void setRazorpayKeySecret(String razorpayKeySecret) { this.razorpayKeySecret = razorpayKeySecret; }

    public String getRazorpayWebhookSecret() { return razorpayWebhookSecret; }
    public void setRazorpayWebhookSecret(String razorpayWebhookSecret) { this.razorpayWebhookSecret = razorpayWebhookSecret; }

    public int getMaxRetryAttempts() { return maxRetryAttempts; }
    public void setMaxRetryAttempts(int maxRetryAttempts) { this.maxRetryAttempts = maxRetryAttempts; }

    public int getRetryDelayMinutes() { return retryDelayMinutes; }
    public void setRetryDelayMinutes(int retryDelayMinutes) { this.retryDelayMinutes = retryDelayMinutes; }

    public int getAsyncPoolSize() { return asyncPoolSize; }
    public void setAsyncPoolSize(int asyncPoolSize) { this.asyncPoolSize = asyncPoolSize; }

    public int getPaymentTimeoutMinutes() { return paymentTimeoutMinutes; }
    public void setPaymentTimeoutMinutes(int paymentTimeoutMinutes) { this.paymentTimeoutMinutes = paymentTimeoutMinutes; }

    public int getIdempotencyCacheTtlMinutes() { return idempotencyCacheTtlMinutes; }
    public void setIdempotencyCacheTtlMinutes(int idempotencyCacheTtlMinutes) { this.idempotencyCacheTtlMinutes = idempotencyCacheTtlMinutes; }

    public int getWebhookRetryAttempts() { return webhookRetryAttempts; }
    public void setWebhookRetryAttempts(int webhookRetryAttempts) { this.webhookRetryAttempts = webhookRetryAttempts; }
}
