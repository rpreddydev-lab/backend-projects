package com.smsmaster.config;

import com.smsmaster.domain.SmsProvider;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.List;

@ConfigurationProperties(prefix = "app.sms")
@Validated
public class SmsProperties {

    /** Active provider backend: TWILIO, AWS_SNS, or MOCK. */
    private SmsProvider provider = SmsProvider.MOCK;

    // ── Twilio ─────────────────────────────────────────────────────────────
    private String twilioAccountSid  = "ACtest";
    private String twilioAuthToken   = "testtoken";
    private String twilioFromNumber  = "+15005550006";

    // ── AWS SNS ────────────────────────────────────────────────────────────
    private String awsRegion         = "us-east-1";
    private String awsAccessKey      = "key";
    private String awsSecretKey      = "secret";
    private String awsSnsTopicArn    = "";

    // ── General ────────────────────────────────────────────────────────────
    @Min(1) private int maxRetryAttempts = 3;
    @Min(1) private int retryDelayMinutes = 5;
    @Min(1) private int asyncPoolSize = 10;
    @Min(1) private int otpExpiryMinutes = 10;
    @Min(4) private int otpLength = 6;
    @Min(1) private int rateLimit = 100;
    private boolean auditEnabled = true;

    // ── Getters / setters ──────────────────────────────────────────────────

    public SmsProvider getProvider() { return provider; }
    public void setProvider(SmsProvider provider) { this.provider = provider; }

    public String getTwilioAccountSid() { return twilioAccountSid; }
    public void setTwilioAccountSid(String twilioAccountSid) { this.twilioAccountSid = twilioAccountSid; }

    public String getTwilioAuthToken() { return twilioAuthToken; }
    public void setTwilioAuthToken(String twilioAuthToken) { this.twilioAuthToken = twilioAuthToken; }

    public String getTwilioFromNumber() { return twilioFromNumber; }
    public void setTwilioFromNumber(String twilioFromNumber) { this.twilioFromNumber = twilioFromNumber; }

    public String getAwsRegion() { return awsRegion; }
    public void setAwsRegion(String awsRegion) { this.awsRegion = awsRegion; }

    public String getAwsAccessKey() { return awsAccessKey; }
    public void setAwsAccessKey(String awsAccessKey) { this.awsAccessKey = awsAccessKey; }

    public String getAwsSecretKey() { return awsSecretKey; }
    public void setAwsSecretKey(String awsSecretKey) { this.awsSecretKey = awsSecretKey; }

    public String getAwsSnsTopicArn() { return awsSnsTopicArn; }
    public void setAwsSnsTopicArn(String awsSnsTopicArn) { this.awsSnsTopicArn = awsSnsTopicArn; }

    public int getMaxRetryAttempts() { return maxRetryAttempts; }
    public void setMaxRetryAttempts(int maxRetryAttempts) { this.maxRetryAttempts = maxRetryAttempts; }

    public int getRetryDelayMinutes() { return retryDelayMinutes; }
    public void setRetryDelayMinutes(int retryDelayMinutes) { this.retryDelayMinutes = retryDelayMinutes; }

    public int getAsyncPoolSize() { return asyncPoolSize; }
    public void setAsyncPoolSize(int asyncPoolSize) { this.asyncPoolSize = asyncPoolSize; }

    public int getOtpExpiryMinutes() { return otpExpiryMinutes; }
    public void setOtpExpiryMinutes(int otpExpiryMinutes) { this.otpExpiryMinutes = otpExpiryMinutes; }

    public int getOtpLength() { return otpLength; }
    public void setOtpLength(int otpLength) { this.otpLength = otpLength; }

    public int getRateLimit() { return rateLimit; }
    public void setRateLimit(int rateLimit) { this.rateLimit = rateLimit; }

    public boolean isAuditEnabled() { return auditEnabled; }
    public void setAuditEnabled(boolean auditEnabled) { this.auditEnabled = auditEnabled; }
}
