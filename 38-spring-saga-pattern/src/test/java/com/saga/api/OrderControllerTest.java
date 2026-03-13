package com.saga.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.saga.dto.CreateOrderRequest;
import com.saga.model.Order;
import com.saga.model.SagaState;
import com.saga.repository.OrderRepository;
import com.saga.repository.SagaLogRepository;
import com.saga.service.OrderSagaOrchestrator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(OrderController.class)
class OrderControllerTest {

    @Autowired MockMvc    mockMvc;
    @Autowired ObjectMapper objectMapper;

    @MockBean OrderSagaOrchestrator orchestrator;
    @MockBean OrderRepository       orderRepository;
    @MockBean SagaLogRepository     sagaLogRepository;

    // -----------------------------------------------------------------------
    // POST /api/orders
    // -----------------------------------------------------------------------

    @Test
    void createOrder_validRequest_returns201() throws Exception {
        Order order = buildOrder(SagaState.PAYMENT_PENDING);
        when(orchestrator.startSaga(anyString(), anyString(), anyInt(), any(BigDecimal.class)))
                .thenReturn(order);

        CreateOrderRequest req = new CreateOrderRequest("CUST1", "PROD1", 3, new BigDecimal("199.99"));
        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sagaState").value("PAYMENT_PENDING"))
                .andExpect(jsonPath("$.customerId").value("CUST1"));
    }

    @Test
    void createOrder_missingCustomerId_returns400() throws Exception {
        CreateOrderRequest req = new CreateOrderRequest("", "PROD1", 1, new BigDecimal("10.00"));
        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createOrder_zeroQuantity_returns400() throws Exception {
        CreateOrderRequest req = new CreateOrderRequest("C1", "P1", 0, new BigDecimal("10.00"));
        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
    }

    // -----------------------------------------------------------------------
    // GET /api/orders/{id}
    // -----------------------------------------------------------------------

    @Test
    void getOrder_existingId_returns200() throws Exception {
        Order order = buildOrder(SagaState.COMPLETED);
        when(orderRepository.findById(order.getId())).thenReturn(Optional.of(order));

        mockMvc.perform(get("/api/orders/{id}", order.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sagaState").value("COMPLETED"));
    }

    @Test
    void getOrder_unknownId_returns404() throws Exception {
        when(orderRepository.findById(anyString())).thenReturn(Optional.empty());
        mockMvc.perform(get("/api/orders/unknown-id"))
                .andExpect(status().isNotFound());
    }

    // -----------------------------------------------------------------------
    // GET /api/orders/{id}/logs
    // -----------------------------------------------------------------------

    @Test
    void getLogs_existingOrder_returnsEmptyList() throws Exception {
        Order order = buildOrder(SagaState.COMPLETED);
        when(orderRepository.existsById(order.getId())).thenReturn(true);
        when(sagaLogRepository.findByOrderIdOrderByOccurredAtAsc(order.getId()))
                .thenReturn(Collections.emptyList());

        mockMvc.perform(get("/api/orders/{id}/logs", order.getId()))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void getLogs_unknownOrder_returns404() throws Exception {
        when(orderRepository.existsById(anyString())).thenReturn(false);
        mockMvc.perform(get("/api/orders/bad-id/logs"))
                .andExpect(status().isNotFound());
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private Order buildOrder(SagaState state) {
        Order o = new Order("CUST1", "PROD1", 2, new BigDecimal("50.00"), UUID.randomUUID().toString());
        o.setSagaState(state);
        try {
            var f = Order.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(o, UUID.randomUUID().toString());
        } catch (Exception e) { throw new RuntimeException(e); }
        return o;
    }
}
