package com.bootinternals.autoconfig;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * GreetingProperties — bound from application.yml under prefix "app.greeting".
 *
 * INTERVIEW:
 *   @ConfigurationProperties is type-safe property binding.
 *   Requires either:
 *     a) @EnableConfigurationProperties(GreetingProperties.class) on a @Configuration, or
 *     b) @ConfigurationPropertiesScan on the main class.
 *   Unlike @Value, it supports relaxed binding (kebab-case, camelCase, UPPER_CASE all map).
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "app.greeting")
public class GreetingProperties {
    private boolean enabled = true;
    private String prefix = "Hello";
    private String suffix = "!";
}
