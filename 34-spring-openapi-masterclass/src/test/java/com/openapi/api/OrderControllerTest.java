package com.openapi.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.openapi.domain.OrderStatus;
import com.openapi.dto.OrderItemRequest;
import com.openapi.dto.OrderRequest;
import com.openapi.dto.OrderResponse;
import com.openapi.service.OrderService;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(OrderController.class)
class OrderControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @MockBean  OrderService orderService;

    private OrderResponse sampleOrder() {
        OrderResponse r = new OrderResponse();
        r.setId(1L);
        r.setOrderNumber("ORD-ABCD1234");
        r.setCustomerName("Alice Smith");
        r.setCustomerEmail("alice@example.com");
        r.setStatus(OrderStatus.PENDING);
        r.setTotalAmount(new BigDecimal("75.00"));
        r.setItems(List.of());
        r.setCreatedAt(Instant.now());
        return r;
    }

    private OrderRequest sampleRequest() {
        OrderItemRequest item = new OrderItemRequest();
        item.setProductId(1L);
        item.setQuantity(3);

        OrderRequest req = new OrderRequest();
        req.setCustomerName("Alice Smith");
        req.setCustomerEmail("alice@example.com");
        req.setItems(List.of(item));
        return req;
    }

    @Test @DisplayName("GET /api/v1/orders returns 200")
    void findAll() throws Exception {
        when(orderService.findAll()).thenReturn(List.of(sampleOrder()));
        mockMvc.perform(get("/api/v1/orders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].orderNumber").value("ORD-ABCD1234"));
    }

    @Test @DisplayName("GET /api/v1/orders/{id} returns 200")
    void findById() throws Exception {
        when(orderService.findById(1L)).thenReturn(sampleOrder());
        mockMvc.perform(get("/api/v1/orders/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerName").value("Alice Smith"));
    }

    @Test @DisplayName("GET /api/v1/orders/{id} returns 404")
    void findById_notFound() throws Exception {
        when(orderService.findById(anyLong())).thenThrow(new EntityNotFoundException("Order not found: 99"));
        mockMvc.perform(get("/api/v1/orders/99"))
                .andExpect(status().isNotFound());
    }

    @Test @DisplayName("POST /api/v1/orders returns 201")
    void create() throws Exception {
        when(orderService.create(any())).thenReturn(sampleOrder());
        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sampleRequest())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test @DisplayName("POST /api/v1/orders returns 400 for empty items")
    void create_invalidNoItems() throws Exception {
        OrderRequest bad = new OrderRequest();
        bad.setCustomerName("Alice");
        bad.setCustomerEmail("alice@example.com");
        bad.setItems(List.of());
        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(bad)))
                .andExpect(status().isBadRequest());
    }

    @Test @DisplayName("PATCH /api/v1/orders/{id}/status returns 200")
    void updateStatus() throws Exception {
        OrderResponse confirmed = sampleOrder();
        confirmed.setStatus(OrderStatus.CONFIRMED);
        when(orderService.updateStatus(1L, OrderStatus.CONFIRMED)).thenReturn(confirmed);
        mockMvc.perform(patch("/api/v1/orders/1/status")
                        .param("status", "CONFIRMED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test @DisplayName("DELETE /api/v1/orders/{id} returns 204 (cancel)")
    void cancel() throws Exception {
        doNothing().when(orderService).cancel(1L);
        mockMvc.perform(delete("/api/v1/orders/1"))
                .andExpect(status().isNoContent());
    }

    @Test @DisplayName("DELETE /api/v1/orders/{id} returns 409 for shipped order")
    void cancel_shipped_returns409() throws Exception {
        doThrow(new IllegalStateException("Cannot cancel order in status: SHIPPED"))
                .when(orderService).cancel(2L);
        mockMvc.perform(delete("/api/v1/orders/2"))
                .andExpect(status().isConflict());
    }
}
