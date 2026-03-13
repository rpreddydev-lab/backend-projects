package com.aop.service;

import com.aop.annotation.*;
import com.aop.domain.Order;
import com.aop.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * OrderService — the TARGET bean that all aspects are applied to.
 *
 * Each method is annotated with one or more custom annotations so the
 * corresponding aspects can intercept it. This lets us demonstrate every
 * advice type in a realistic context.
 *
 * INTERVIEW NOTE:
 *   Spring wraps this bean in an AOP PROXY at startup.
 *   Because OrderService is a concrete class (not an interface), Spring uses
 *   CGLIB to generate a subclass proxy.
 *   If OrderService implemented an interface, Spring would use JDK Dynamic Proxy.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;

    /**
     * @Loggable    → LoggingAspect runs @Before + @AfterReturning
     * @Auditable   → AuditAspect persists an audit_log record
     * @PerformanceTracked → PerformanceAspect warns if > 200 ms
     */
    @Loggable
    @Auditable(action = "CREATE_ORDER")
    @PerformanceTracked(thresholdMs = 200)
    @Transactional
    public Order createOrder(Order order) {
        log.info("[OrderService] Creating order for {}", order.getCustomerEmail());
        return orderRepository.save(order);
    }

    /**
     * @PerformanceTracked with a tight threshold to trigger the slow-call warning in demo.
     */
    @Loggable(logArgs = false)
    @PerformanceTracked(thresholdMs = 50)
    @Transactional(readOnly = true)
    public List<Order> getAllOrders() {
        log.info("[OrderService] Fetching all orders");
        return orderRepository.findAll();
    }

    @Loggable
    @PerformanceTracked
    @Transactional(readOnly = true)
    public Order getOrderById(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new OrderNotFoundException("Order not found: " + id));
    }

    /**
     * @RequiresRole → SecurityAspect checks role BEFORE method executes.
     * If role check fails, method never runs.
     */
    @Loggable
    @Auditable(action = "CANCEL_ORDER")
    @RequiresRole("ADMIN")
    @Transactional
    public Order cancelOrder(Long id) {
        Order order = getOrderById(id);
        order.setStatus(Order.OrderStatus.CANCELLED);
        return orderRepository.save(order);
    }

    /**
     * @Retryable → RetryAspect retries up to 3 times on RuntimeException.
     * Demonstrates @Around with exception-triggered re-invocation.
     */
    @Loggable
    @Retryable(maxAttempts = 3, delayMs = 50)
    public String callExternalPaymentService(String orderId) {
        log.info("[OrderService] Calling external payment service for order {}", orderId);
        // Simulates a flaky external service — fails 2/3 of the time in demo
        if (Math.random() < 0.66) {
            throw new RuntimeException("Payment service temporarily unavailable");
        }
        return "PAYMENT_SUCCESS:" + orderId;
    }

    /**
     * @Loggable with logArgs=false — demonstrates annotation attribute control in the aspect.
     */
    @Loggable(logArgs = false, logResult = false)
    @Transactional(readOnly = true)
    public List<Order> getOrdersByCustomer(String email) {
        return orderRepository.findByCustomerEmail(email);
    }

    // -----------------------------------------------------------------------
    // Self-invocation demonstration — CRITICAL interview concept
    // -----------------------------------------------------------------------

    /**
     * PUBLIC method — aspect WILL intercept this (called via proxy)
     */
    @Loggable
    public String publicMethod() {
        log.info("[OrderService] publicMethod() called through proxy");
        return selfInvokedMethod(); // SELF-INVOCATION — aspect WON'T intercept selfInvokedMethod
    }

    /**
     * Called FROM publicMethod() — aspects are BYPASSED because it's not called through the proxy.
     * This is the most common AOP interview trap.
     *
     * FIX: inject the bean into itself via ApplicationContext, or use AopContext.currentProxy()
     */
    @Loggable
    public String selfInvokedMethod() {
        log.info("[OrderService] selfInvokedMethod() — aspects skipped!");
        return "self-invoked";
    }

    // -----------------------------------------------------------------------
    // Domain exception
    // -----------------------------------------------------------------------
    public static class OrderNotFoundException extends RuntimeException {
        public OrderNotFoundException(String msg) { super(msg); }
    }
}
