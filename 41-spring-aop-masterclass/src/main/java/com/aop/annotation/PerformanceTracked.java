package com.aop.annotation;

import java.lang.annotation.*;

/**
 * Marks a method to be monitored for performance.
 * PerformanceAspect logs a WARNING when execution exceeds the threshold.
 *
 * Usage:
 *   @PerformanceTracked(thresholdMs = 500)
 *   public List<Order> getAllOrders() { ... }
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface PerformanceTracked {
    /** Warn if execution exceeds this many milliseconds. Default 200ms. */
    long thresholdMs() default 200;
}
