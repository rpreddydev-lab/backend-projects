package com.bootinternals.autoconfig;

/**
 * GreetingService — a simple service that could be provided by a custom starter.
 *
 * INTERVIEW: A Spring Boot starter typically contains:
 *  1. An auto-configuration class annotated with @AutoConfiguration
 *  2. A service / template class (this one)
 *  3. META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports
 *     (Spring Boot 2.7+ replacement for spring.factories)
 *  4. Optional @ConfigurationProperties class for user-defined properties.
 */
public interface GreetingService {
    String greet(String name);
}
