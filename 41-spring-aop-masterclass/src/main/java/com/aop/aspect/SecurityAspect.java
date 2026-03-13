package com.aop.aspect;

import com.aop.annotation.RequiresRole;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * SecurityAspect — demonstrates @Before advice that can ABORT execution.
 *
 * INTERVIEW IMPORTANT:
 *   @Before CANNOT stop the method from executing by returning early.
 *   To abort execution, you must THROW an exception from @Before.
 *   That exception propagates to the caller and the target method never runs.
 *
 *   If you need to conditionally run the target method, use @Around instead.
 *
 * @Order(0) — must run BEFORE @Around advices so security is checked first
 */
@Slf4j
@Aspect
@Component
@Order(0)
public class SecurityAspect {

    /**
     * Intercepts any method annotated with @RequiresRole.
     * Binds the annotation instance via parameter name matching.
     */
    @Before("@annotation(requiresRole)")
    public void checkRole(JoinPoint jp, RequiresRole requiresRole) {
        String required = requiresRole.value();
        String current  = UserContext.getCurrentUser() != null
                ? UserContext.getCurrentRole()
                : "ANONYMOUS";

        log.info("[SECURITY] Checking role: required={}, current={}", required, current);

        if (!required.equalsIgnoreCase(current)) {
            throw new AccessDeniedException(
                    "Access denied — method '" + jp.getSignature().getName()
                    + "' requires role '" + required + "', but caller has '" + current + "'");
        }

        log.info("[SECURITY] Role check PASSED for {}", jp.getSignature().getName());
    }

    public static class AccessDeniedException extends RuntimeException {
        public AccessDeniedException(String message) { super(message); }
    }
}
