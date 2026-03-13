package com.bootinternals.autoconfig;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * GreetingAutoConfiguration — simulates what a real Spring Boot starter's
 * auto-configuration class looks like.
 *
 * INTERVIEW KEY POINTS:
 *  @AutoConfiguration          — marks this as an auto-config (replaces @Configuration
 *                                 when listed in AutoConfiguration.imports).
 *  @ConditionalOnMissingBean   — only creates the bean if the user hasn't provided one.
 *                                 This is the "backing off" mechanism every starter uses.
 *  @ConditionalOnProperty      — only activates when the property is set to "true".
 *  @EnableConfigurationProperties — binds the properties class automatically.
 *
 * How auto-configuration is discovered (Spring Boot 2.7+):
 *   META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports
 *   — one fully-qualified class name per line.
 *
 * Before 2.7 (still supported):
 *   META-INF/spring.factories
 *   org.springframework.boot.autoconfigure.EnableAutoConfiguration=\
 *     com.bootinternals.autoconfig.GreetingAutoConfiguration
 *
 * NOTE: In this demo project GreetingAutoConfiguration lives inside the same
 * module that is component-scanned, so @Configuration is used to keep it simple.
 * In a real starter it would use @AutoConfiguration + AutoConfiguration.imports.
 */
@Configuration               // ← use @AutoConfiguration + imports file in a real starter
@ConditionalOnProperty(name = "app.greeting.enabled", havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(GreetingProperties.class)
public class GreetingAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean(GreetingService.class)
    public GreetingService greetingService(GreetingProperties props) {
        return name -> props.getPrefix() + ", " + name + props.getSuffix();
    }
}
