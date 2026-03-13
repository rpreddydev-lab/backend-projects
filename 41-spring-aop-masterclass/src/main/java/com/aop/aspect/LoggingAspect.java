package com.aop.aspect;

import com.aop.annotation.Loggable;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.*;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.Arrays;

/**
 * LoggingAspect — demonstrates ALL FIVE advice types.
 *
 * INTERVIEW CHEAT SHEET:
 * ┌────────────────────┬────────────────────────────────────────────────────────────┐
 * │ Advice             │ When it runs                                               │
 * ├────────────────────┼────────────────────────────────────────────────────────────┤
 * │ @Before            │ Before method executes (can NOT stop execution)            │
 * │ @After             │ After method exits (success OR exception)  = "finally"     │
 * │ @AfterReturning    │ Only after SUCCESSFUL return (can inspect return value)    │
 * │ @AfterThrowing     │ Only when method throws (can inspect exception)            │
 * │ @Around            │ Wraps the entire execution; can prevent/modify/retry       │
 * └────────────────────┴────────────────────────────────────────────────────────────┘
 *
 * @Order(1) — lowest number = OUTERMOST proxy layer (runs first on entry, last on exit)
 */
@Slf4j
@Aspect
@Component
@Order(1)
public class LoggingAspect {

    // -----------------------------------------------------------------------
    // POINTCUT EXPRESSIONS — reusable named pointcuts
    // -----------------------------------------------------------------------

    /**
     * Any method in com.aop.service package or sub-packages.
     * "execution" pointcut: execution(<modifiers>? <return-type> <declaring-type>.<method>(<params>))
     */
    @Pointcut("execution(* com.aop.service.*.*(..))")
    public void serviceLayer() {}

    /**
     * Any method annotated with @Loggable — annotation-driven pointcut.
     * Matches regardless of package or class.
     */
    @Pointcut("@annotation(com.aop.annotation.Loggable)")
    public void loggableMethod() {}

    /**
     * Composed pointcut: service layer AND annotated with @Loggable
     */
    @Pointcut("serviceLayer() && loggableMethod()")
    public void loggableServiceMethod() {}

    // -----------------------------------------------------------------------
    // @Before — runs before the method; cannot stop execution (use @Around for that)
    // -----------------------------------------------------------------------
    @Before("loggableMethod() && @annotation(loggable)")
    public void logBefore(JoinPoint jp, Loggable loggable) {
        MethodSignature sig = (MethodSignature) jp.getSignature();
        String className  = sig.getDeclaringType().getSimpleName();
        String methodName = sig.getName();

        if (loggable.logArgs()) {
            log.info("→ [{}.{}] args={}", className, methodName,
                    Arrays.toString(jp.getArgs()));
        } else {
            log.info("→ [{}.{}] (args hidden)", className, methodName);
        }
    }

    // -----------------------------------------------------------------------
    // @AfterReturning — runs only on SUCCESSFUL completion; can inspect return value
    // returning="result" binds the return value to the parameter
    // -----------------------------------------------------------------------
    @AfterReturning(
        pointcut = "loggableMethod() && @annotation(loggable)",
        returning = "result"
    )
    public void logAfterReturning(JoinPoint jp, Loggable loggable, Object result) {
        String methodName = jp.getSignature().getName();
        if (loggable.logResult()) {
            log.info("← [{}.{}] returned={}", jp.getSignature().getDeclaringType().getSimpleName(),
                    methodName, result);
        } else {
            log.info("← [{}.{}] completed", jp.getSignature().getDeclaringType().getSimpleName(), methodName);
        }
    }

    // -----------------------------------------------------------------------
    // @AfterThrowing — runs only when method throws; can inspect but NOT suppress exception
    // throwing="ex" binds the exception to the parameter
    // To suppress, you MUST use @Around
    // -----------------------------------------------------------------------
    @AfterThrowing(
        pointcut = "serviceLayer()",
        throwing = "ex"
    )
    public void logAfterThrowing(JoinPoint jp, Exception ex) {
        log.error("✗ [{}.{}] threw {} — {}",
                jp.getSignature().getDeclaringType().getSimpleName(),
                jp.getSignature().getName(),
                ex.getClass().getSimpleName(),
                ex.getMessage());
    }

    // -----------------------------------------------------------------------
    // @After — always runs (like finally); cannot access return value or exception
    // Use for cleanup / metric tagging that must ALWAYS happen
    // -----------------------------------------------------------------------
    @After("serviceLayer()")
    public void logAfter(JoinPoint jp) {
        log.debug("◈ [{}.{}] completed (success or failure)",
                jp.getSignature().getDeclaringType().getSimpleName(),
                jp.getSignature().getName());
    }

    // -----------------------------------------------------------------------
    // POINTCUT EXPRESSION REFERENCE (interview quick reference in comments)
    // -----------------------------------------------------------------------
    /*
     * execution(* com.aop.service.*.*(..))
     *   └─ any method, any class in service package, any args
     *
     * execution(public * *(..))
     *   └─ any public method anywhere
     *
     * execution(* com.aop.service.OrderService.get*(..))
     *   └─ methods starting with "get" in OrderService
     *
     * within(com.aop.service.*)
     *   └─ any joinpoint within service package (type-based, not method-based)
     *
     * @annotation(com.aop.annotation.Loggable)
     *   └─ method annotated with @Loggable
     *
     * @within(org.springframework.stereotype.Service)
     *   └─ any method in a @Service-annotated class
     *
     * args(java.lang.String, ..)
     *   └─ first arg is String, any remaining args
     *
     * bean(orderService)
     *   └─ Spring-specific: targets the bean named "orderService"
     *
     * this(com.aop.service.OrderService)
     *   └─ the proxy IS-A OrderService (matches for subclass proxy)
     *
     * target(com.aop.service.OrderService)
     *   └─ the TARGET object IS-A OrderService (matches the real object)
     */
}
