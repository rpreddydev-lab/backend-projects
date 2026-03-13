package com.cloud.masterclass.controller;

import com.cloud.masterclass.dto.OrderDto;
import com.cloud.masterclass.exception.OrderNotFoundException;
import com.cloud.masterclass.model.OrderStatus;
import com.cloud.masterclass.service.OrderService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.kafka.KafkaAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Controller slice tests for {@link OrderController}.
 *
 * <p>Uses {@code @WebMvcTest} — loads only the web layer (no DB, no Kafka, no AWS).
 * Tests HTTP status codes, request validation, response body shape, and error handling.
 *
 * <p>Kafka autoconfiguration is explicitly excluded because it is on the classpath
 * but has no broker available during unit tests.
 */
@WebMvcTest(controllers = OrderController.class,
            excludeAutoConfiguration = KafkaAutoConfiguration.class)
class OrderControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @MockBean  OrderService orderService;

    // -----------------------------------------------------------------------
    // POST /api/v1/orders
    // -----------------------------------------------------------------------

    @Test
    void createOrder_returns201_withLocationHeader() throws Exception {
        OrderDto.CreateRequest request = new OrderDto.CreateRequest();
        request.setCustomerId("cust-1");
        request.setCustomerEmail("user@example.com");
        request.setProductName("Widget");
        request.setQuantity(2);
        request.setUnitPrice(new BigDecimal("9.99"));

        OrderDto.Response response = buildResponse("ref-abc-123", "cust-1", OrderStatus.PENDING);
        when(orderService.createOrder(any())).thenReturn(response);

        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/orders/ref-abc-123"))
                .andExpect(jsonPath("$.orderReference").value("ref-abc-123"))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void createOrder_returns400_whenCustomerIdMissing() throws Exception {
        OrderDto.CreateRequest request = new OrderDto.CreateRequest();
        // customerId intentionally blank
        request.setCustomerEmail("user@example.com");
        request.setProductName("Widget");
        request.setQuantity(1);
        request.setUnitPrice(new BigDecimal("5.00"));

        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation Error"));
    }

    @Test
    void createOrder_returns400_whenQuantityIsZero() throws Exception {
        OrderDto.CreateRequest request = new OrderDto.CreateRequest();
        request.setCustomerId("cust-1");
        request.setCustomerEmail("user@example.com");
        request.setProductName("Widget");
        request.setQuantity(0);  // invalid
        request.setUnitPrice(new BigDecimal("5.00"));

        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createOrder_returns400_whenEmailInvalid() throws Exception {
        OrderDto.CreateRequest request = new OrderDto.CreateRequest();
        request.setCustomerId("cust-1");
        request.setCustomerEmail("not-an-email");  // invalid
        request.setProductName("Widget");
        request.setQuantity(1);
        request.setUnitPrice(new BigDecimal("5.00"));

        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    // -----------------------------------------------------------------------
    // GET /api/v1/orders/{orderReference}
    // -----------------------------------------------------------------------

    @Test
    void getOrder_returns200_whenFound() throws Exception {
        OrderDto.Response response = buildResponse("ref-abc", "cust-1", OrderStatus.CONFIRMED);
        when(orderService.getOrderByReference("ref-abc")).thenReturn(response);

        mockMvc.perform(get("/api/v1/orders/ref-abc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderReference").value("ref-abc"))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.customerId").value("cust-1"));
    }

    @Test
    void getOrder_returns404_whenNotFound() throws Exception {
        when(orderService.getOrderByReference("missing"))
                .thenThrow(new OrderNotFoundException("missing"));

        mockMvc.perform(get("/api/v1/orders/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Order Not Found"))
                .andExpect(jsonPath("$.status").value(404));
    }

    // -----------------------------------------------------------------------
    // GET /api/v1/orders (paginated)
    // -----------------------------------------------------------------------

    @Test
    void getOrders_returnsPaginatedResults() throws Exception {
        List<OrderDto.Response> orders = List.of(
                buildResponse("ref-1", "cust-1", OrderStatus.PENDING),
                buildResponse("ref-2", "cust-2", OrderStatus.CONFIRMED));
        var page = new PageImpl<>(orders, PageRequest.of(0, 20), 2);
        when(orderService.getOrders(any())).thenReturn(page);

        mockMvc.perform(get("/api/v1/orders?page=0&size=20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    // -----------------------------------------------------------------------
    // PATCH /api/v1/orders/{orderReference}/status
    // -----------------------------------------------------------------------

    @Test
    void updateStatus_returns200_withUpdatedOrder() throws Exception {
        OrderDto.UpdateStatusRequest req = new OrderDto.UpdateStatusRequest();
        req.setStatus(OrderStatus.CONFIRMED);

        OrderDto.Response response = buildResponse("ref-abc", "cust-1", OrderStatus.CONFIRMED);
        when(orderService.updateOrderStatus("ref-abc", OrderStatus.CONFIRMED)).thenReturn(response);

        mockMvc.perform(patch("/api/v1/orders/ref-abc/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    void updateStatus_returns404_whenOrderNotFound() throws Exception {
        OrderDto.UpdateStatusRequest req = new OrderDto.UpdateStatusRequest();
        req.setStatus(OrderStatus.CONFIRMED);

        when(orderService.updateOrderStatus(eq("missing"), any()))
                .thenThrow(new OrderNotFoundException("missing"));

        mockMvc.perform(patch("/api/v1/orders/missing/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isNotFound());
    }

    // -----------------------------------------------------------------------
    // GET /api/v1/orders/customer/{customerId}
    // -----------------------------------------------------------------------

    @Test
    void getOrdersByCustomer_returnsList() throws Exception {
        List<OrderDto.Response> orders = List.of(
                buildResponse("ref-1", "cust-99", OrderStatus.DELIVERED));
        when(orderService.getOrdersByCustomer("cust-99")).thenReturn(orders);

        mockMvc.perform(get("/api/v1/orders/customer/cust-99"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].orderReference").value("ref-1"))
                .andExpect(jsonPath("$[0].status").value("DELIVERED"));
    }

    // -----------------------------------------------------------------------
    // Helper
    // -----------------------------------------------------------------------

    private OrderDto.Response buildResponse(String ref, String customerId, OrderStatus status) {
        return OrderDto.Response.builder()
                .id(1L)
                .orderReference(ref)
                .customerId(customerId)
                .customerEmail(customerId + "@test.com")
                .productName("Test Product")
                .quantity(1)
                .unitPrice(new BigDecimal("10.00"))
                .totalAmount(new BigDecimal("10.00"))
                .status(status)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();
    }
}
