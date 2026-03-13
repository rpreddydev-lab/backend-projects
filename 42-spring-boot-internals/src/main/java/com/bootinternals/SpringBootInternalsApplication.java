package com.bootinternals;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Spring Boot Internals Masterclass
 *
 * Topics covered:
 *  1. BeanPostProcessor — TimingBeanPostProcessor wraps interface beans with JDK proxy
 *  2. MonitoredMethodRegistry — scans for @Monitored at startup
 *  3. Bean lifecycle — @PostConstruct, InitializingBean, SmartLifecycle
 *  4. Application Events — publish/subscribe with @EventListener
 *  5. Auto-configuration — @AutoConfiguration, @ConditionalOnMissingBean
 *  6. @ConfigurationProperties — type-safe property binding
 *  7. @Conditional variants — property, class, missing-bean
 *  8. DispatcherServlet pipeline — HandlerInterceptor, ResponseBodyAdvice, @ControllerAdvice
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class SpringBootInternalsApplication {

    public static void main(String[] args) {
        SpringApplication.run(SpringBootInternalsApplication.class, args);
    }
}
