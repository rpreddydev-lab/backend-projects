package com.aop.annotation;

import java.lang.annotation.*;

/**
 * Marks a method for structured logging.
 * LoggingAspect will log entry, exit, and any exceptions.
 *
 * Usage:
 *   @Loggable
 *   public Order createOrder(...) { ... }
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface Loggable {
    /** Include method arguments in the log output? */
    boolean logArgs() default true;
    /** Include return value in the log output? */
    boolean logResult() default true;
}
