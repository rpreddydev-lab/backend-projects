package com.aop.aspect;

import com.aop.annotation.PerformanceTracked;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * PerformanceAspect — demonstrates @Around advice.
 *
 * @Around is the most powerful advice type:
 *   - Controls whether the target method runs at all (call proceed() or not)
 *   - Can modify arguments before passing to the method
 *   - Can modify the return value
 *   - Can suppress or replace exceptions
 *   - Wraps the entire execution — entry + exit + exception handling
 *
 * Uses ProceedingJoinPoint (not JoinPoint) — the extra proceed() call is required.
 *
 * @Order(2) — runs INSIDE LoggingAspect (LoggingAspect is outermost at @Order(1))
 */
@Slf4j
@Aspect
@Component
@Order(2)
@RequiredArgsConstructor
public class PerformanceAspect {

    private final MeterRegistry meterRegistry;

    /**
     * Intercepts any method annotated with @PerformanceTracked.
     *
     * @param pjp     ProceedingJoinPoint — gives access to proceed()
     * @param tracked the annotation instance — access thresholdMs
     */
    @Around("@annotation(tracked)")
    public Object measureExecutionTime(ProceedingJoinPoint pjp,
                                       PerformanceTracked tracked) throws Throwable {

        MethodSignature sig = (MethodSignature) pjp.getSignature();
        String className    = sig.getDeclaringType().getSimpleName();
        String methodName   = sig.getName();
        String metricName   = "method.execution." + className + "." + methodName;

        long start = System.currentTimeMillis();
        Object result;

        try {
            // *** CRITICAL: must call proceed() to actually invoke the target method ***
            // If you don't call proceed(), the target method NEVER executes.
            result = pjp.proceed();
        } catch (Throwable ex) {
            // Record failed execution too
            long elapsed = System.currentTimeMillis() - start;
            recordMetric(metricName + ".error", elapsed);
            throw ex; // re-throw — don't suppress
        }

        long elapsed = System.currentTimeMillis() - start;
        recordMetric(metricName, elapsed);

        if (elapsed > tracked.thresholdMs()) {
            log.warn("⚠ SLOW [{}.{}] took {}ms — threshold={}ms",
                    className, methodName, elapsed, tracked.thresholdMs());
        } else {
            log.debug("⏱ [{}.{}] took {}ms", className, methodName, elapsed);
        }

        return result;
    }

    private void recordMetric(String name, long elapsedMs) {
        try {
            meterRegistry.timer(name).record(elapsedMs, java.util.concurrent.TimeUnit.MILLISECONDS);
        } catch (Exception ignored) {
            // metric recording should never break the main flow
        }
    }

    // -----------------------------------------------------------------------
    // @Around pointcut on all service methods — alternative to annotation approach
    // Shows execution-based pointcut with @Around
    // -----------------------------------------------------------------------
    @Pointcut("execution(* com.aop.service.*.*(..))")
    public void serviceLayer() {}

    /**
     * Example: @Around on a pointcut expression (not annotation).
     * Commented out to avoid double-advising — enabled to demonstrate the pattern.
     *
     * @Around("serviceLayer()")
     * public Object aroundAll(ProceedingJoinPoint pjp) throws Throwable {
     *     log.debug("→ around: {}", pjp.getSignature().getName());
     *     Object result = pjp.proceed();      // call the real method
     *     log.debug("← around: {}", pjp.getSignature().getName());
     *     return result;
     * }
     */
}
