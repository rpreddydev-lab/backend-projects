package com.bootinternals.lifecycle;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * LifecycleBean — demonstrates the FULL initialisation sequence of a Spring bean.
 *
 * INTERVIEW: Bean initialisation order (fastest to know by heart):
 *  1. Constructor
 *  2. Dependency injection (setter / field injection)
 *  3. BeanPostProcessor.postProcessBeforeInitialization
 *  4. @PostConstruct
 *  5. InitializingBean.afterPropertiesSet()
 *  6. @Bean(initMethod = "...")
 *  7. BeanPostProcessor.postProcessAfterInitialization
 *
 * Destruction order (reverse):
 *  1. @PreDestroy
 *  2. DisposableBean.destroy()
 *  3. @Bean(destroyMethod = "...")
 */
@Slf4j
@Component
public class LifecycleBean implements InitializingBean {

    public LifecycleBean() {
        log.info("[LIFECYCLE] 1. Constructor called");
    }

    @PostConstruct
    public void postConstruct() {
        log.info("[LIFECYCLE] 4. @PostConstruct — dependencies are injected, bean is usable");
    }

    @Override
    public void afterPropertiesSet() {
        log.info("[LIFECYCLE] 5. InitializingBean.afterPropertiesSet() — alternative to @PostConstruct");
    }

    @PreDestroy
    public void preDestroy() {
        log.info("[LIFECYCLE] @PreDestroy — context is shutting down, release resources here");
    }

    // ---------------------------------------------------------------
    // Application Events
    // ---------------------------------------------------------------

    @EventListener(ContextRefreshedEvent.class)
    public void onContextRefreshed(ContextRefreshedEvent event) {
        log.info("[EVENT] ContextRefreshedEvent — context fully started (fired on refresh, can fire multiple times)");
    }

    @EventListener(ContextClosedEvent.class)
    public void onContextClosed(ContextClosedEvent event) {
        log.info("[EVENT] ContextClosedEvent — context is being closed");
    }
}
