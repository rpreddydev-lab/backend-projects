package com.microservices.orderservice.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.microservices.orderservice.dto.OrderDto;
import com.microservices.orderservice.exception.InsufficientStockException;
import com.microservices.orderservice.exception.OrderNotFoundException;
import com.microservices.orderservice.model.OrderStatus;
import com.microservices.orderservice.service.OrderService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Web-layer slice tests for {@link OrderController}.
 *
 * Spring Cloud concepts exercised:
 * - Config Server + Eureka + Kafka/Stream are disabled (no infra needed).
 * - InventoryClient (Feign) + Resilience4j are mocked via OrderService MockBean.
 * - Spring Cloud Stream (StreamBridge) is hidden behind the OrderService mock.
 * - Validation is exercised: missing fields → 400.
 */
@WebMvcTest(OrderController.class)
@TestPropertySource(properties = {
    "spring.config.import=",
    "spring.cloud.config.enabled=false",
    "eureka.client.enabled=false",
    "spring.cloud.discovery.enabled=false",
    "spring.cloud.bus.enabled=false",
    "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.kafka.KafkaAutoConfiguration"
})
class OrderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private OrderService orderService;

    @Autowired
    private ObjectMapper objectMapper;

    // ── Helper ────────────────────────────────────────────────────────────────

    private OrderDto.CreateRequest validRequest() {
        OrderDto.CreateRequest r = new OrderDto.CreateRequest();
        r.setCustomerId("CUST-001");
        r.setProductCode("SKU-A");
        r.setProductName("Widget Pro");
        r.setQuantity(2);
        r.setUnitPrice(new BigDecimal("15.00"));
        return r;
    }

    private OrderDto.Response pendingResponse(String ref) {
        OrderDto.Response r = new OrderDto.Response();
        r.setId(1L);
        r.setOrderReference(ref);
        r.setCustomerId("CUST-001");
        r.setProductCode("SKU-A");
        r.setProductName("Widget Pro");
        r.setQuantity(2);
        r.setUnitPrice(new BigDecimal("15.00"));
        r.setTotalAmount(new BigDecimal("30.00"));
        r.setStatus(OrderStatus.PENDING);
        r.setCreatedAt(Instant.now());
        r.setUpdatedAt(Instant.now());
        return r;
    }

    // ── POST /orders ──────────────────────────────────────────────────────────

    @Test
    @DisplayName("POST /orders — valid request → 201 Created with order reference")
    void createOrder_validRequest_returns201() throws Exception {
        given(orderService.createOrder(any(OrderDto.CreateRequest.class)))
                .willReturn(pendingResponse("ORD-ABC12345"));

        mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderReference").value("ORD-ABC12345"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.totalAmount").value(30.00));
    }

    @Test
    @DisplayName("POST /orders — out of stock → 409 Conflict")
    void createOrder_outOfStock_returns409() throws Exception {
        given(orderService.createOrder(any(OrderDto.CreateRequest.class)))
                .willThrow(new InsufficientStockException("SKU-A has insufficient stock"));

        mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest())))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("POST /orders — missing customerId → 400 Bad Request")
    void createOrder_missingCustomerId_returns400() throws Exception {
        OrderDto.CreateRequest invalid = validRequest();
        invalid.setCustomerId(null);

        mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /orders — quantity 0 → 400 Bad Request (min=1)")
    void createOrder_zeroQuantity_returns400() throws Exception {
        OrderDto.CreateRequest invalid = validRequest();
        invalid.setQuantity(0);

        mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /orders — negative unit price → 400 Bad Request")
    void createOrder_negativePrice_returns400() throws Exception {
        OrderDto.CreateRequest invalid = validRequest();
        invalid.setUnitPrice(new BigDecimal("-1.00"));

        mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest());
    }

    // ── GET /orders/{orderReference} ──────────────────────────────────────────

    @Test
    @DisplayName("GET /orders/{ref} — existing order → 200 OK")
    void getOrder_exists_returns200() throws Exception {
        given(orderService.getOrder("ORD-XYZ99999"))
                .willReturn(pendingResponse("ORD-XYZ99999"));

        mockMvc.perform(get("/orders/ORD-XYZ99999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderReference").value("ORD-XYZ99999"))
                .andExpect(jsonPath("$.customerId").value("CUST-001"));
    }

    @Test
    @DisplayName("GET /orders/{ref} — unknown order → 404 Not Found")
    void getOrder_notFound_returns404() throws Exception {
        given(orderService.getOrder("ORD-NOTEXIST"))
                .willThrow(new OrderNotFoundException("Order not found: ORD-NOTEXIST"));

        mockMvc.perform(get("/orders/ORD-NOTEXIST"))
                .andExpect(status().isNotFound());
    }

    // ── GET /orders/customer/{customerId} ─────────────────────────────────────

    @Test
    @DisplayName("GET /orders/customer/{id} — returns list of orders")
    void getOrdersByCustomer_returnsList() throws Exception {
        given(orderService.getOrdersByCustomer("CUST-002"))
                .willReturn(List.of(pendingResponse("ORD-111"), pendingResponse("ORD-222")));

        mockMvc.perform(get("/orders/customer/CUST-002"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].orderReference").value("ORD-111"));
    }

    @Test
    @DisplayName("GET /orders/customer/{id} — no orders → empty list")
    void getOrdersByCustomer_empty_returns200() throws Exception {
        given(orderService.getOrdersByCustomer("CUST-NONE")).willReturn(List.of());

        mockMvc.perform(get("/orders/customer/CUST-NONE"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    // ── DELETE /orders/{orderReference} ───────────────────────────────────────

    @Test
    @DisplayName("DELETE /orders/{ref} — PENDING order → 200 OK with CANCELLED status")
    void cancelOrder_pending_returns200() throws Exception {
        OrderDto.Response cancelled = pendingResponse("ORD-CANCEL1");
        cancelled.setStatus(OrderStatus.CANCELLED);

        given(orderService.cancelOrder("ORD-CANCEL1")).willReturn(cancelled);

        mockMvc.perform(delete("/orders/ORD-CANCEL1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    @DisplayName("DELETE /orders/{ref} — SHIPPED order → 422 Unprocessable Entity")
    void cancelOrder_shipped_returns422() throws Exception {
        given(orderService.cancelOrder("ORD-SHIPPED"))
                .willThrow(new IllegalStateException("Cannot cancel order in status: SHIPPED"));

        mockMvc.perform(delete("/orders/ORD-SHIPPED"))
                .andExpect(status().isUnprocessableEntity());
    }
}
