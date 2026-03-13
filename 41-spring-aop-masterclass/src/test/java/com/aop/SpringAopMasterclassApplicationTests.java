package com.aop;

import com.aop.aspect.UserContext;
import com.aop.domain.AuditLog;
import com.aop.domain.Order;
import com.aop.domain.Order.OrderStatus;
import com.aop.repository.AuditLogRepository;
import com.aop.service.OrderService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class SpringAopMasterclassApplicationTests {

    @Autowired MockMvc mockMvc;

    @Autowired
    private OrderService orderService;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @AfterEach
    void clearUserContext() {
        UserContext.clear();
    }

    // ------------------------------------------------------------------
    // Context loads
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Spring context starts and all beans (including aspects) are wired")
    void contextLoads() {
        assertThat(orderService).isNotNull();
        assertThat(auditLogRepository).isNotNull();
    }

    // ------------------------------------------------------------------
    // AuditAspect — @Auditable methods save records to audit_log
    // ------------------------------------------------------------------

    @Test
    @DisplayName("AuditAspect persists an AuditLog entry after createOrder")
    void auditAspect_savesAuditLog_onCreateOrder() {
        UserContext.setUser("test-user", "USER");

        long countBefore = auditLogRepository.count();

        Order order = Order.builder()
                .product("Audit Test Widget")
                .quantity(2)
                .price(BigDecimal.valueOf(19.99))
                .customerEmail("audit@test.com")
                .status(OrderStatus.PENDING)
                .build();

        orderService.createOrder(order);

        long countAfter = auditLogRepository.count();
        assertThat(countAfter).isGreaterThan(countBefore);

        List<AuditLog> logs = auditLogRepository.findTop20ByOrderByCreatedAtDesc();
        assertThat(logs).isNotEmpty();
        AuditLog latest = logs.get(0);
        assertThat(latest.getAction()).isEqualTo("CREATE_ORDER");
        assertThat(latest.isSuccess()).isTrue();
        assertThat(latest.getPerformedBy()).isEqualTo("test-user");
    }

    // ------------------------------------------------------------------
    // SecurityAspect — @RequiresRole allows ADMIN
    // ------------------------------------------------------------------

    @Test
    @DisplayName("SecurityAspect allows ADMIN to cancel an order")
    void securityAspect_allowsAdmin_toCancelOrder() {
        UserContext.setUser("admin", "ADMIN");

        Order order = orderService.createOrder(Order.builder()
                .product("Security Item")
                .quantity(1)
                .price(BigDecimal.TEN)
                .customerEmail("sec@test.com")
                .status(OrderStatus.PENDING)
                .build());

        Order cancelled = orderService.cancelOrder(order.getId());
        assertThat(cancelled.getStatus()).isEqualTo(OrderStatus.CANCELLED);
    }

    // ------------------------------------------------------------------
    // SecurityAspect — @RequiresRole blocks USER
    // ------------------------------------------------------------------

    @Test
    @DisplayName("SecurityAspect throws when USER role tries to cancel")
    void securityAspect_blocksUser_fromCancelOrder() {
        // First create order as ADMIN
        UserContext.setUser("admin", "ADMIN");
        Order order = orderService.createOrder(Order.builder()
                .product("Block Test")
                .quantity(1)
                .price(BigDecimal.ONE)
                .customerEmail("block@test.com")
                .status(OrderStatus.PENDING)
                .build());

        // Now try to cancel as USER — should be denied
        UserContext.setUser("regular-user", "USER");
        assertThatThrownBy(() -> orderService.cancelOrder(order.getId()))
                .isInstanceOf(Exception.class)
                .hasMessageContaining("ADMIN");
    }

    // ------------------------------------------------------------------
    // RetryAspect — callExternalPaymentService retries on failure
    // ------------------------------------------------------------------

    @Test
    @DisplayName("RetryAspect retries and eventually succeeds or throws RuntimeException")
    void retryAspect_retriesOnFailure() {
        // callExternalPaymentService randomly throws 2/3 of the time.
        // With maxAttempts=3 we may succeed or exhaust all retries.
        // Assert that if it throws, it's a RuntimeException (not something unexpected).
        try {
            String result = orderService.callExternalPaymentService("TEST-001");
            assertThat(result).startsWith("PAYMENT_SUCCESS:");
        } catch (RuntimeException ex) {
            // All 3 attempts failed — that's expected behaviour for this demo
            assertThat(ex.getMessage()).contains("temporarily unavailable");
        }
    }

    // ------------------------------------------------------------------
    // Order CRUD
    // ------------------------------------------------------------------

    @Test
    @DisplayName("createOrder and getOrderById round-trip")
    void createAndFindOrder() {
        UserContext.setUser("crud-user", "USER");

        Order order = Order.builder()
                .product("Round Trip Widget")
                .quantity(5)
                .price(BigDecimal.valueOf(49.95))
                .customerEmail("crud@test.com")
                .status(OrderStatus.PENDING)
                .build();

        Order saved = orderService.createOrder(order);
        assertThat(saved.getId()).isNotNull();

        Order found = orderService.getOrderById(saved.getId());
        assertThat(found.getProduct()).isEqualTo("Round Trip Widget");
    }

    @Test
    @DisplayName("getOrderById throws OrderNotFoundException for unknown id")
    void getOrderById_throwsForUnknownId() {
        assertThatThrownBy(() -> orderService.getOrderById(Long.MAX_VALUE))
                .isInstanceOf(OrderService.OrderNotFoundException.class);
    }

    // ------------------------------------------------------------------
    // REST endpoint tests via MockMvc
    // ------------------------------------------------------------------

    @Test
    @DisplayName("GET /api/aop/demo returns index map")
    void aopDemoIndex_returnsEndpoints() throws Exception {
        mockMvc.perform(get("/api/aop/demo"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$['GET /api/aop/demo/logging']").isString());
    }

    @Test
    @DisplayName("GET /api/aop/demo/logging triggers LoggingAspect")
    void loggingDemo_returnsOrder() throws Exception {
        mockMvc.perform(get("/api/aop/demo/logging"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.message").isString())
               .andExpect(jsonPath("$.savedOrder").isMap());
    }

    @Test
    @DisplayName("GET /api/aop/demo/performance triggers PerformanceAspect")
    void performanceDemo_returnsResult() throws Exception {
        mockMvc.perform(get("/api/aop/demo/performance"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.elapsedMs").isNumber())
               .andExpect(jsonPath("$.orderCount").isNumber());
    }

    @Test
    @DisplayName("GET /api/aop/demo/audit returns audit log entries")
    void auditDemo_returnsLogs() throws Exception {
        mockMvc.perform(get("/api/aop/demo/audit"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$").isArray());
    }

    @Test
    @DisplayName("GET /api/aop/demo/security/ok returns result for ADMIN")
    void securityOk_returnsForAdmin() throws Exception {
        mockMvc.perform(get("/api/aop/demo/security/ok"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.message").isString());
    }

    @Test
    @DisplayName("GET /api/aop/demo/security/denied returns 403")
    void securityDenied_returns403() throws Exception {
        mockMvc.perform(get("/api/aop/demo/security/denied"))
               .andExpect(status().isForbidden())
               .andExpect(jsonPath("$.message").isString());
    }

    @Test
    @DisplayName("GET /actuator/health returns UP")
    void actuatorHealth_isUp() throws Exception {
        mockMvc.perform(get("/actuator/health"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    @DisplayName("GET /api/orders/{id} for unknown order returns 404")
    void getOrder_notFound_returns404() throws Exception {
        mockMvc.perform(get("/api/orders/999999"))
               .andExpect(status().isNotFound());
    }
}
