package com.smsmaster.provider;

import com.smsmaster.config.SmsProperties;
import com.smsmaster.domain.SmsProvider;
import com.twilio.Twilio;
import com.twilio.exception.ApiException;
import com.twilio.rest.api.v2010.account.Message;
import com.twilio.type.PhoneNumber;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * SMS provider backed by Twilio REST API.
 *
 * <p>Active when {@code app.sms.provider=TWILIO}.
 */
@Component
@ConditionalOnProperty(name = "app.sms.provider", havingValue = "TWILIO")
public class TwilioSmsProvider implements SmsSenderProvider {

    private static final Logger log = LoggerFactory.getLogger(TwilioSmsProvider.class);

    private final SmsProperties props;

    public TwilioSmsProvider(SmsProperties props) {
        this.props = props;
    }

    @PostConstruct
    void init() {
        Twilio.init(props.getTwilioAccountSid(), props.getTwilioAuthToken());
        log.info("Twilio provider initialised, from={}", props.getTwilioFromNumber());
    }

    @Override
    public String send(String to, String from, String body) {
        String sender = (from != null && !from.isBlank()) ? from : props.getTwilioFromNumber();
        try {
            Message msg = Message.creator(
                    new PhoneNumber(to),
                    new PhoneNumber(sender),
                    body)
                .create();
            log.info("Twilio: sent sid={} to={}", msg.getSid(), to);
            return msg.getSid();
        } catch (ApiException ex) {
            throw new SmsSendProviderException("Twilio API error: " + ex.getMessage(), ex);
        }
    }

    @Override
    public SmsProvider providerName() {
        return SmsProvider.TWILIO;
    }

    @Override
    public boolean isHealthy() {
        try {
            // Verifying the account credentials is a lightweight probe
            com.twilio.rest.api.v2010.Account.fetcher(props.getTwilioAccountSid()).fetch();
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
