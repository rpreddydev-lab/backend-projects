package com.smsmaster.provider;

import com.smsmaster.domain.SmsProvider;

/**
 * Strategy interface for SMS provider backends.
 *
 * <p>Implementations: {@link TwilioSmsProvider}, {@link AwsSnsSmsProvider},
 * {@link MockSmsProvider}.
 */
public interface SmsSenderProvider {

    /**
     * Send a text message.
     *
     * @param to   E.164 destination number
     * @param from E.164 sender number (may be ignored by some providers)
     * @param body message text
     * @return provider-assigned message ID / SID
     * @throws SmsSendProviderException on provider error
     */
    String send(String to, String from, String body);

    /** Which provider this implementation represents. */
    SmsProvider providerName();

    /**
     * Lightweight connectivity probe used by the health indicator.
     *
     * @return {@code true} if the provider is reachable
     */
    boolean isHealthy();
}
