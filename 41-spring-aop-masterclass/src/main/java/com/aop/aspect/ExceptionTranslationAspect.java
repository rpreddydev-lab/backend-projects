package com.aop.aspect;

import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterThrowing;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

/**
 * ExceptionTranslationAspect — demonstrates @AfterThrowing advice.
 *
 * INTERVIEW KEY POINTS:
 *   1. @AfterThrowing OBSERVES an exception — it cannot suppress or replace it.
 *      The original exception will always propagate to the caller.
 *
 *   2. If you need to TRANSFORM an exception (e.g. wrap it) use @Around and
 *      catch inside your advice, then throw a different exception.
 *
 *   3. The 'throwing' attribute must match the parameter name exactly.
 *
 *   4. Spring's own PersistenceExceptionTranslationPostProcessor already does
 *      DataAccessException translation — this aspect mirrors that idea for
 *      illustration purposes.
 *
 * @Order(5) — outermost observing layer after all other aspects have run
 */
@Slf4j
@Aspect
@Component
@Order(5)
public class ExceptionTranslationAspect {

    /** Matches any method in any service class under com.aop.service */
    @Pointcut("execution(* com.aop.service.*.*(..))")
    public void serviceLayer() {}

    /**
     * Observe every exception thrown by the service layer.
     * The 'throwing' attribute narrows the advice to Throwable (catches all).
     */
    @AfterThrowing(pointcut = "serviceLayer()", throwing = "ex")
    public void onServiceException(JoinPoint jp, Throwable ex) {
        String method = jp.getSignature().toShortString();

        if (ex instanceof DataAccessException dae) {
            // In a real app you could publish an event, send to a dead-letter queue, etc.
            log.error("[EXCEPTION-TRANSLATION] Data access failure in {}: {}", method, dae.getMessage());
            // NOTE: We CANNOT replace the exception here — must use @Around for that.
            //       Uncomment the @Around version below if you want true translation.
        } else if (ex instanceof IllegalArgumentException iae) {
            log.warn("[EXCEPTION-TRANSLATION] Validation failure in {}: {}", method, iae.getMessage());
        } else {
            log.error("[EXCEPTION-TRANSLATION] Unexpected exception in {} — {}: {}",
                    method, ex.getClass().getSimpleName(), ex.getMessage());
        }
    }

    // ---------------------------------------------------------------
    // DEMO: How to REPLACE an exception using @Around (commented out)
    // ---------------------------------------------------------------
    //
    // @Around("serviceLayer()")
    // public Object translateDataAccessExceptions(ProceedingJoinPoint pjp) throws Throwable {
    //     try {
    //         return pjp.proceed();
    //     } catch (DataAccessException ex) {
    //         throw new ServiceUnavailableException("Database is temporarily unavailable", ex);
    //     }
    // }
}
