package com.paymentgateway.config;

import com.paymentgateway.provider.PaymentGatewayProvider;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * Exposes /actuator/health/paymentGateway
 */
@Component("paymentGateway")
public class PaymentHealthIndicator implements HealthIndicator {

    private final PaymentGatewayProvider provider;

    public PaymentHealthIndicator(PaymentGatewayProvider provider) {
        this.provider = provider;
    }

    @Override
    public Health health() {
        try {
            boolean healthy = provider.isHealthy();
            if (healthy) {
                return Health.up()
                    .withDetail("provider", provider.providerName().name())
                    .withDetail("status", "UP")
                    .build();
            } else {
                return Health.down()
                    .withDetail("provider", provider.providerName().name())
                    .withDetail("status", "Provider unreachable")
                    .build();
            }
        } catch (Exception e) {
            return Health.down(e)
                .withDetail("provider", provider.providerName().name())
                .build();
        }
    }
}
