package com.aop.controller;

import com.aop.aspect.UserContext;
import com.aop.domain.AuditLog;
import com.aop.domain.Order;
import com.aop.domain.Order.OrderStatus;
import com.aop.repository.AuditLogRepository;
import com.aop.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * AopDemoController — HTTP endpoints that illustrate each aspect behaviour.
 *
 * All endpoints are under /api/aop/demo/
 */
@RestController
@RequestMapping("/api/aop/demo")
@RequiredArgsConstructor
public class AopDemoController {

    private final OrderService      orderService;
    private final AuditLogRepository auditLogRepository;

    // ------------------------------------------------------------------
    // Index — lists all available demo endpoints
    // ------------------------------------------------------------------

    @GetMapping
    public Map<String, String> index() {
        Map<String, String> demos = new LinkedHashMap<>();
        demos.put("GET /api/aop/demo/logging",         "LoggingAspect — all 5 advice types via createOrder");
        demos.put("GET /api/aop/demo/performance",     "PerformanceAspect — slow call to trigger threshold warning");
        demos.put("GET /api/aop/demo/audit",           "AuditAspect — view recent audit_log entries");
        demos.put("GET /api/aop/demo/security/ok",     "SecurityAspect — ADMIN role passes");
        demos.put("GET /api/aop/demo/security/denied", "SecurityAspect — USER role is rejected");
        demos.put("GET /api/aop/demo/retry",           "RetryAspect — callExternalPaymentService retries on failure");
        demos.put("GET /api/aop/demo/self-invocation", "Self-invocation trap — inner call bypasses proxy");
        return demos;
    }

    // ------------------------------------------------------------------
    // LoggingAspect demo
    // ------------------------------------------------------------------

    @GetMapping("/logging")
    public ResponseEntity<Map<String, Object>> demoLogging() {
        UserContext.setUser("demo-user", "USER");
        try {
            Order order = Order.builder()
                    .product("Demo Widget")
                    .quantity(1)
                    .price(BigDecimal.valueOf(9.99))
                    .customerEmail("demo@example.com")
                    .status(OrderStatus.PENDING)
                    .build();
            Order saved = orderService.createOrder(order);
            return ResponseEntity.ok(Map.of(
                    "message", "Check the console — LoggingAspect fired @Before, @AfterReturning, @After",
                    "savedOrder", saved
            ));
        } finally {
            UserContext.clear();
        }
    }

    // ------------------------------------------------------------------
    // PerformanceAspect demo
    // ------------------------------------------------------------------

    @GetMapping("/performance")
    public ResponseEntity<Map<String, Object>> demoPerformance() {
        // getAllOrders has thresholdMs=50; if DB has many rows it may trigger warning
        long start = System.currentTimeMillis();
        List<Order> orders = orderService.getAllOrders();
        long elapsed = System.currentTimeMillis() - start;
        return ResponseEntity.ok(Map.of(
                "message", "Check console for [SLOW] warning if elapsed > 50 ms",
                "elapsedMs", elapsed,
                "orderCount", orders.size()
        ));
    }

    // ------------------------------------------------------------------
    // AuditAspect demo — view persisted audit_log entries
    // ------------------------------------------------------------------

    @GetMapping("/audit")
    public List<AuditLog> demoAudit() {
        return auditLogRepository.findTop20ByOrderByCreatedAtDesc();
    }

    // ------------------------------------------------------------------
    // SecurityAspect demo
    // ------------------------------------------------------------------

    @GetMapping("/security/ok")
    public ResponseEntity<Map<String, Object>> demoSecurityOk() {
        UserContext.setUser("admin-user", "ADMIN");
        try {
            // Need an order to cancel — create one first
            Order order = orderService.createOrder(Order.builder()
                    .product("Security Test")
                    .quantity(1)
                    .price(BigDecimal.ONE)
                    .customerEmail("admin@example.com")
                    .status(OrderStatus.PENDING)
                    .build());

            Order cancelled = orderService.cancelOrder(order.getId());
            return ResponseEntity.ok(Map.of(
                    "message", "ADMIN role satisfied @RequiresRole — cancellation succeeded",
                    "order", cancelled
            ));
        } finally {
            UserContext.clear();
        }
    }

    @GetMapping("/security/denied")
    public ResponseEntity<Map<String, Object>> demoSecurityDenied() {
        UserContext.setUser("regular-user", "USER");
        try {
            // cancelOrder requires ADMIN — this will throw AccessDeniedException
            orderService.cancelOrder(1L);
            return ResponseEntity.ok(Map.of("message", "This should not happen"));
        } catch (Exception ex) {
            return ResponseEntity.status(403).body(Map.of(
                    "message", "SecurityAspect blocked the call as expected",
                    "error", ex.getMessage()
            ));
        } finally {
            UserContext.clear();
        }
    }

    // ------------------------------------------------------------------
    // RetryAspect demo
    // ------------------------------------------------------------------

    @GetMapping("/retry")
    public ResponseEntity<Map<String, Object>> demoRetry() {
        try {
            String result = orderService.callExternalPaymentService("ORDER-DEMO-001");
            return ResponseEntity.ok(Map.of(
                    "message", "Succeeded (check console for retry attempts)",
                    "result", result
            ));
        } catch (Exception ex) {
            return ResponseEntity.status(503).body(Map.of(
                    "message", "All retry attempts exhausted (check console)",
                    "error", ex.getMessage()
            ));
        }
    }

    // ------------------------------------------------------------------
    // Self-invocation trap demo
    // ------------------------------------------------------------------

    @GetMapping("/self-invocation")
    public ResponseEntity<Map<String, Object>> demoSelfInvocation() {
        // publicMethod() calls selfInvokedMethod() internally.
        // selfInvokedMethod() is @Loggable but the aspect will NOT fire
        // because the call bypasses the Spring proxy.
        String result = orderService.publicMethod();
        return ResponseEntity.ok(Map.of(
                "message", "Check console — @Loggable on selfInvokedMethod() was NOT triggered",
                "explanation", "this.selfInvokedMethod() uses 'this' reference, not the proxy",
                "result", result
        ));
    }
}
