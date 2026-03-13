package com.bootinternals.bpp;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.stereotype.Component;

import java.lang.annotation.*;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * AuditableBeanPostProcessor — scans every bean for methods annotated with
 * {@link Monitored} and registers them in a central registry.
 *
 * Demonstrates the INSPECTION pattern: using BeanPostProcessor to build
 * metadata at startup rather than wrapping beans.
 *
 * INTERVIEW NOTE:
 *   Spring's own @Transactional, @Cacheable, @Async detection all rely on
 *   BeanPostProcessor subclasses (AbstractAdvisingBeanPostProcessor etc.)
 *   doing exactly this kind of annotation scanning.
 */
@Slf4j
@Component
public class MonitoredMethodRegistry implements BeanPostProcessor {

    private final List<String> monitoredMethods = new ArrayList<>();

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) throws BeansException {
        for (Method method : bean.getClass().getDeclaredMethods()) {
            if (method.isAnnotationPresent(Monitored.class)) {
                String entry = beanName + "#" + method.getName();
                monitoredMethods.add(entry);
                log.info("[MONITOR-REGISTRY] Registered @Monitored method: {}", entry);
            }
        }
        return bean;
    }

    public List<String> getMonitoredMethods() {
        return List.copyOf(monitoredMethods);
    }

    // ------------------------------------------------------------------
    // Custom annotation — lives here for co-location in the demo
    // ------------------------------------------------------------------

    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @Documented
    public @interface Monitored {
        String description() default "";
    }
}
