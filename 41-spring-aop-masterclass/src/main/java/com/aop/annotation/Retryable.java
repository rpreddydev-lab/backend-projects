package com.aop.annotation;

import java.lang.annotation.*;

/**
 * Marks a method to be retried on exception.
 * RetryAspect will retry the method up to maxAttempts times,
 * with exponential backoff between attempts.
 *
 * Usage:
 *   @Retryable(maxAttempts = 3, delayMs = 100)
 *   public String callExternalService() { ... }
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface Retryable {
    /** Maximum number of attempts (including first try). Default 3. */
    int maxAttempts() default 3;
    /** Initial delay in milliseconds between retries. Default 100ms. */
    long delayMs() default 100;
    /** Exceptions that should trigger a retry. Default: any Exception. */
    Class<? extends Exception>[] retryOn() default { Exception.class };
}
