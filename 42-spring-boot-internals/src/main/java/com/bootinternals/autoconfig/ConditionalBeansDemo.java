package com.bootinternals.autoconfig;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * ConditionalBeansDemo — a @Configuration showing all common @Conditional variants.
 *
 * INTERVIEW CHEAT SHEET:
 * ┌────────────────────────────────┬────────────────────────────────────────────────────┐
 * │ Annotation                     │ Creates bean when...                               │
 * ├────────────────────────────────┼────────────────────────────────────────────────────┤
 * │ @ConditionalOnProperty         │ specified property has the expected value           │
 * │ @ConditionalOnMissingBean      │ NO bean of the given type exists yet               │
 * │ @ConditionalOnBean             │ a bean of the given type DOES exist                │
 * │ @ConditionalOnClass            │ specified class is on the classpath                 │
 * │ @ConditionalOnMissingClass     │ specified class is NOT on the classpath             │
 * │ @ConditionalOnExpression       │ SpEL expression evaluates to true                  │
 * │ @ConditionalOnWebApplication   │ application is a web app                           │
 * │ @ConditionalOnCloudPlatform    │ running on specified cloud platform                 │
 * └────────────────────────────────┴────────────────────────────────────────────────────┘
 */
@Slf4j
@Configuration
public class ConditionalBeansDemo {

    /**
     * Created only when "app.feature.cache=true" (default false).
     * Simulates a cache service that is opt-in.
     */
    @Bean("featureCacheService")
    @ConditionalOnProperty(name = "app.feature.cache", havingValue = "true")
    public String cacheService() {
        log.info("[CONDITIONAL] featureCacheService created — app.feature.cache=true");
        return "CACHE_SERVICE_ACTIVE";
    }

    /**
     * Created only when H2 is on the classpath.
     * Real example: DataSourceAutoConfiguration uses @ConditionalOnClass(DataSource.class).
     */
    @Bean("h2Detector")
    @ConditionalOnClass(name = "org.h2.Driver")
    public String h2Detector() {
        log.info("[CONDITIONAL] h2Detector — H2 driver is on classpath");
        return "H2_DETECTED";
    }

    /**
     * Fallback bean — only created when no GreetingService exists.
     * Same pattern used by every Spring Boot starter.
     */
    @Bean("fallbackGreeting")
    @ConditionalOnMissingBean(GreetingService.class)
    public String fallbackGreeting() {
        log.info("[CONDITIONAL] fallbackGreeting created — no GreetingService found");
        return "FALLBACK_GREETING";
    }
}
