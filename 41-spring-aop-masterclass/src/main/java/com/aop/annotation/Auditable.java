package com.aop.annotation;

import java.lang.annotation.*;

/**
 * Marks a method to be recorded in the audit log.
 * AuditAspect persists every call (success or failure) to the audit_log table.
 *
 * Usage:
 *   @Auditable(action = "CREATE_ORDER")
 *   public Order createOrder(...) { ... }
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface Auditable {
    /** Human-readable action name stored in audit_log.action */
    String action() default "";
}
