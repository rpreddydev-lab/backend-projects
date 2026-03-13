package com.bootinternals.autoconfig;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * AppProperties — application-level @ConfigurationProperties.
 *
 * Maps all properties under "app" prefix from application.yml.
 *
 * INTERVIEW:
 *   Prefer @ConfigurationProperties over @Value for:
 *   - Groups of related properties (avoids many @Value fields)
 *   - Validation via JSR-303 (@Validated + @NotNull etc.)
 *   - Relaxed binding: "app.maxRetry", "APP_MAX_RETRY", "app.max-retry" all bind.
 *   - IDE auto-completion via spring-boot-configuration-processor.
 */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app")
public class AppProperties {
    private String name = "spring-boot-internals";
    private int maxRetry = 3;
    private Greeting greeting = new Greeting();

    @Getter
    @Setter
    public static class Greeting {
        private boolean enabled = true;
        private String prefix = "Hello";
        private String suffix = "!";
    }
}
