package com.gateway.config;

import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig.SlidingWindowType;
import org.springframework.cloud.circuitbreaker.resilience4j.ReactiveResilience4JCircuitBreakerFactory;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JConfigBuilder;
import org.springframework.cloud.client.circuitbreaker.Customizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * CircuitBreakerConfig — configures Resilience4j circuit breakers used by the
 * gateway's CircuitBreaker GatewayFilter.
 *
 * Per-service circuit breaker instances:
 *   - user-service-cb   : aggressive (50% failure threshold, 10s window)
 *   - order-service-cb  : moderate  (60% failure threshold, 15s window)
 *   - product-service-cb: lenient   (70% failure threshold, 20s window)
 *   - default           : fallback defaults
 */
@Configuration
public class CircuitBreakerConfiguration {

    @Bean
    public Customizer<ReactiveResilience4JCircuitBreakerFactory> defaultCircuitBreakerCustomizer() {
        return factory -> factory.configureDefault(id -> new Resilience4JConfigBuilder(id)
                .circuitBreakerConfig(
                        io.github.resilience4j.circuitbreaker.CircuitBreakerConfig.custom()
                                .slidingWindowType(SlidingWindowType.COUNT_BASED)
                                .slidingWindowSize(10)
                                .failureRateThreshold(60.0f)
                                .waitDurationInOpenState(Duration.ofSeconds(30))
                                .permittedNumberOfCallsInHalfOpenState(3)
                                .slowCallDurationThreshold(Duration.ofSeconds(5))
                                .slowCallRateThreshold(80.0f)
                                .build())
                .timeLimiterConfig(
                        io.github.resilience4j.timelimiter.TimeLimiterConfig.custom()
                                .timeoutDuration(Duration.ofSeconds(10))
                                .build())
                .build());
    }

    @Bean
    public Customizer<ReactiveResilience4JCircuitBreakerFactory> userServiceCircuitBreaker() {
        return factory -> factory.configure(builder -> builder
                .circuitBreakerConfig(
                        io.github.resilience4j.circuitbreaker.CircuitBreakerConfig.custom()
                                .slidingWindowSize(10)
                                .failureRateThreshold(50.0f)
                                .waitDurationInOpenState(Duration.ofSeconds(20))
                                .permittedNumberOfCallsInHalfOpenState(2)
                                .build())
                .timeLimiterConfig(
                        io.github.resilience4j.timelimiter.TimeLimiterConfig.custom()
                                .timeoutDuration(Duration.ofSeconds(5))
                                .build()),
                "user-service-cb");
    }

    @Bean
    public Customizer<ReactiveResilience4JCircuitBreakerFactory> orderServiceCircuitBreaker() {
        return factory -> factory.configure(builder -> builder
                .circuitBreakerConfig(
                        io.github.resilience4j.circuitbreaker.CircuitBreakerConfig.custom()
                                .slidingWindowSize(15)
                                .failureRateThreshold(60.0f)
                                .waitDurationInOpenState(Duration.ofSeconds(30))
                                .permittedNumberOfCallsInHalfOpenState(3)
                                .build())
                .timeLimiterConfig(
                        io.github.resilience4j.timelimiter.TimeLimiterConfig.custom()
                                .timeoutDuration(Duration.ofSeconds(8))
                                .build()),
                "order-service-cb");
    }
}
