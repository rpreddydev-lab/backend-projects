package com.emailmaster.config;

import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/**
 * Actuator health indicator that probes the configured SMTP server.
 *
 * <p>Exposed at {@code GET /actuator/health/mail}.
 * Uses {@link JavaMailSender#createMimeMessage()} as a lightweight connectivity probe.
 */
@Component("mail")
public class EmailHealthIndicator implements HealthIndicator {

    private final JavaMailSender mailSender;

    public EmailHealthIndicator(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    @Override
    public Health health() {
        try {
            // createMimeMessage() connects to the SMTP server — if it throws the server is down
            mailSender.createMimeMessage();
            return Health.up()
                .withDetail("smtp", "reachable")
                .build();
        } catch (Exception ex) {
            return Health.down()
                .withDetail("smtp", "unreachable")
                .withDetail("error", ex.getMessage())
                .build();
        }
    }
}
