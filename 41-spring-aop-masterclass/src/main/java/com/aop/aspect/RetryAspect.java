package com.aop.aspect;

import com.aop.annotation.Retryable;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * RetryAspect — demonstrates advanced @Around that re-invokes pjp.proceed().
 *
 * INTERVIEW KEY POINT:
 *   pjp.proceed() can be called MULTIPLE TIMES in an @Around advice.
 *   This is how retry, fallback, and caching aspects work.
 *   You can also pass modified arguments: pjp.proceed(newArgs).
 *
 * @Order(4) — innermost, so retries see the full aspect stack on each attempt
 */
@Slf4j
@Aspect
@Component
@Order(4)
public class RetryAspect {

    @Around("@annotation(retryable)")
    public Object retryOnFailure(ProceedingJoinPoint pjp, Retryable retryable) throws Throwable {
        int maxAttempts = retryable.maxAttempts();
        long delayMs    = retryable.delayMs();
        String method   = pjp.getSignature().getName();

        Throwable lastException = null;

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                log.info("[RETRY] {}: attempt {}/{}", method, attempt, maxAttempts);
                Object result = pjp.proceed(); // call the real method
                if (attempt > 1) {
                    log.info("[RETRY] {}: succeeded on attempt {}", method, attempt);
                }
                return result;

            } catch (Throwable ex) {
                lastException = ex;

                // Check if this exception type should trigger a retry
                boolean shouldRetry = shouldRetryOn(ex, retryable.retryOn());

                if (!shouldRetry) {
                    log.warn("[RETRY] {}: exception {} is not retryable — failing immediately",
                            method, ex.getClass().getSimpleName());
                    throw ex;
                }

                if (attempt < maxAttempts) {
                    log.warn("[RETRY] {}: attempt {}/{} failed ({}), retrying in {}ms",
                            method, attempt, maxAttempts, ex.getMessage(), delayMs);
                    sleep(delayMs * attempt); // exponential backoff: delay × attempt number
                } else {
                    log.error("[RETRY] {}: all {} attempts exhausted — giving up", method, maxAttempts);
                }
            }
        }

        throw lastException; // all attempts failed — re-throw the last exception
    }

    private boolean shouldRetryOn(Throwable ex, Class<? extends Exception>[] retryOn) {
        for (Class<? extends Exception> clazz : retryOn) {
            if (clazz.isInstance(ex)) return true;
        }
        return false;
    }

    private void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        }
    }
}
