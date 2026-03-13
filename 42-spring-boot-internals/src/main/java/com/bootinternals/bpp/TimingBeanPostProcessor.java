package com.bootinternals.bpp;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.stereotype.Component;

import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * TimingBeanPostProcessor — intercepts every Spring-managed bean after
 * initialisation and wraps interface-based beans in a JDK dynamic proxy
 * that logs method execution time.
 *
 * INTERVIEW KEY POINTS:
 *  1. BeanPostProcessor is the most powerful extension point in the Spring IoC container.
 *  2. postProcessBeforeInitialization  runs BEFORE @PostConstruct / afterPropertiesSet.
 *  3. postProcessAfterInitialization   runs AFTER  @PostConstruct / afterPropertiesSet.
 *  4. Return a DIFFERENT object here to replace the original bean in the context
 *     (basis of Spring AOP proxy creation).
 *  5. Order matters: implement PriorityOrdered / Ordered if you need to control sequencing.
 */
@Slf4j
@Component
public class TimingBeanPostProcessor implements BeanPostProcessor {

    // Keeps per-method call counts for the demo report endpoint
    public static final ConcurrentHashMap<String, AtomicLong> CALL_COUNTS = new ConcurrentHashMap<>();

    @Override
    public Object postProcessBeforeInitialization(Object bean, String beanName) throws BeansException {
        // Called BEFORE init callbacks — good place to inspect / mutate the raw bean
        log.debug("[BPP:BEFORE] bean='{}' class={}", beanName, bean.getClass().getSimpleName());
        return bean; // return unchanged
    }

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) throws BeansException {
        // Only wrap beans in our service/demo packages that implement at least one interface.
        // Skip Spring infrastructure beans (@Configuration classes, BPPs, etc.).
        String pkg = bean.getClass().getPackageName();
        if (!pkg.startsWith("com.bootinternals.service")) {
            return bean;
        }
        Class<?>[] interfaces = bean.getClass().getInterfaces();
        if (interfaces.length == 0) {
            return bean; // CGLIB-style wrapping skipped for brevity
        }

        log.debug("[BPP:AFTER ] wrapping '{}' with timing proxy", beanName);

        return Proxy.newProxyInstance(
                bean.getClass().getClassLoader(),
                interfaces,
                (proxy, method, args) -> {
                    String key = bean.getClass().getSimpleName() + "." + method.getName();
                    CALL_COUNTS.computeIfAbsent(key, k -> new AtomicLong()).incrementAndGet();

                    long start = System.currentTimeMillis();
                    try {
                        return method.invoke(bean, args);
                    } finally {
                        long elapsed = System.currentTimeMillis() - start;
                        log.info("[TIMING] {} completed in {}ms (total calls={})",
                                key, elapsed, CALL_COUNTS.get(key).get());
                    }
                }
        );
    }
}
