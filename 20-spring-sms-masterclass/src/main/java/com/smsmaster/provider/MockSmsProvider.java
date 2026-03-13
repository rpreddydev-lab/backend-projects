package com.smsmaster.provider;

import com.smsmaster.domain.SmsProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * No-op SMS provider for development and testing.
 *
 * <p>Active when {@code app.sms.provider=MOCK} (the default).
 * Logs every message instead of calling a real API.
 */
@Component
@ConditionalOnProperty(name = "app.sms.provider", havingValue = "MOCK", matchIfMissing = true)
public class MockSmsProvider implements SmsSenderProvider {

    private static final Logger log = LoggerFactory.getLogger(MockSmsProvider.class);

    @Override
    public String send(String to, String from, String body) {
        String mockId = "MOCK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        log.info("[MOCK SMS] to={} from={} body='{}' -> messageId={}", to, from, body, mockId);
        return mockId;
    }

    @Override
    public SmsProvider providerName() {
        return SmsProvider.MOCK;
    }

    @Override
    public boolean isHealthy() {
        return true;
    }
}
