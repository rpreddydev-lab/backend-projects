package com.smsmaster.config;

import com.smsmaster.provider.SmsSenderProvider;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * Actuator health indicator for the configured SMS provider.
 * Exposed at {@code GET /actuator/health/sms}.
 */
@Component("sms")
public class SmsHealthIndicator implements HealthIndicator {

    private final SmsSenderProvider provider;

    public SmsHealthIndicator(SmsSenderProvider provider) {
        this.provider = provider;
    }

    @Override
    public Health health() {
        try {
            if (provider.isHealthy()) {
                return Health.up()
                    .withDetail("provider", provider.providerName())
                    .withDetail("status", "reachable")
                    .build();
            } else {
                return Health.down()
                    .withDetail("provider", provider.providerName())
                    .withDetail("status", "unreachable")
                    .build();
            }
        } catch (Exception ex) {
            return Health.down()
                .withDetail("provider", provider.providerName())
                .withDetail("error", ex.getMessage())
                .build();
        }
    }
}
