package com.aop.annotation;

import java.lang.annotation.*;

/**
 * Marks a method that requires the caller to have a specific role.
 * SecurityAspect checks the ThreadLocal role context before execution.
 *
 * Usage:
 *   @RequiresRole("ADMIN")
 *   public void deleteOrder(Long id) { ... }
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequiresRole {
    /** The role required to invoke this method. */
    String value();
}
