package com.designpatterns.proxy;

import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

/**
 * Proxy pattern via Spring AOP — logging proxy wraps UserService.
 * This demonstrates how Spring automatically creates a JDK/CGLIB proxy.
 */
@Aspect @Component @Slf4j
public class UserServiceLoggingProxy {

    @Around("execution(* com.designpatterns.proxy.UserService.*(..))")
    public Object logAndTime(ProceedingJoinPoint pjp) throws Throwable {
        long start = System.currentTimeMillis();
        log.info("[PROXY] Before: {}", pjp.getSignature().toShortString());
        try {
            Object result = pjp.proceed();
            log.info("[PROXY] After: {} returned={} in {}ms",
                    pjp.getSignature().toShortString(), result, System.currentTimeMillis() - start);
            return result;
        } catch (Exception ex) {
            log.error("[PROXY] Exception in {}: {}", pjp.getSignature().toShortString(), ex.getMessage());
            throw ex;
        }
    }
}
