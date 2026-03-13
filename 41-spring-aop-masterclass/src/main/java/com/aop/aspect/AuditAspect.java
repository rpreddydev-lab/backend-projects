package com.aop.aspect;

import com.aop.annotation.Auditable;
import com.aop.domain.AuditLog;
import com.aop.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.Arrays;

/**
 * AuditAspect — persists an audit record for every @Auditable method.
 *
 * Uses @Around to capture BOTH success (return value) and failure (exception)
 * in a single advice method — impossible with @AfterReturning + @AfterThrowing alone
 * because you need to measure time across the whole invocation.
 *
 * @Order(3) — innermost advice (runs last on entry, first on exit)
 */
@Slf4j
@Aspect
@Component
@Order(3)
@RequiredArgsConstructor
public class AuditAspect {

    private final AuditLogRepository auditLogRepository;

    /**
     * Intercept any method annotated with @Auditable.
     *
     * INTERVIEW NOTE: binding the annotation instance via the parameter name
     * lets us read annotation attributes (e.g. auditable.action()) directly.
     */
    @Around("@annotation(auditable)")
    public Object audit(ProceedingJoinPoint pjp, Auditable auditable) throws Throwable {
        MethodSignature sig = (MethodSignature) pjp.getSignature();
        String className   = sig.getDeclaringType().getSimpleName();
        String methodName  = sig.getName();
        String action      = auditable.action().isEmpty() ? methodName : auditable.action();
        String principal   = getCurrentUser();

        long start   = System.currentTimeMillis();
        Object result;

        AuditLog.AuditLogBuilder builder = AuditLog.builder()
                .action(action)
                .targetClass(className)
                .performedBy(principal)
                .arguments(Arrays.toString(pjp.getArgs()));

        try {
            result = pjp.proceed();
            long elapsed = System.currentTimeMillis() - start;

            auditLogRepository.save(builder
                    .returnValue(result != null ? result.toString() : "null")
                    .executionTimeMs(elapsed)
                    .success(true)
                    .build());

            log.info("[AUDIT] {} by {} — OK ({}ms)", action, principal, elapsed);
            return result;

        } catch (Throwable ex) {
            long elapsed = System.currentTimeMillis() - start;

            auditLogRepository.save(builder
                    .executionTimeMs(elapsed)
                    .success(false)
                    .errorMessage(ex.getClass().getSimpleName() + ": " + ex.getMessage())
                    .build());

            log.warn("[AUDIT] {} by {} — FAILED ({}ms): {}", action, principal, elapsed, ex.getMessage());
            throw ex; // always re-throw — audit should never swallow exceptions
        }
    }

    /** Simplified: in real apps use Spring Security's SecurityContextHolder.getContext().getAuthentication() */
    private String getCurrentUser() {
        String user = UserContext.getCurrentUser();
        return user != null ? user : "SYSTEM";
    }
}
