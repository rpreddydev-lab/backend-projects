package com.ddd;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class DddHexagonalArchitectureApplicationTests {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;

    // -------------------------------------------------------------------------
    // Context
    // -------------------------------------------------------------------------
    @Test
    void contextLoads() {}

    // -------------------------------------------------------------------------
    // Architecture overview
    // -------------------------------------------------------------------------
    @Test
    void architectureOverview_returnsInfo() throws Exception {
        mockMvc.perform(get("/api/orders/architecture"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.pattern").value(containsString("Hexagonal")))
               .andExpect(jsonPath("$.domain").isString())
               .andExpect(jsonPath("$.ports_in").isString());
    }

    // -------------------------------------------------------------------------
    // Create order
    // -------------------------------------------------------------------------
    @Test
    void createOrder_returns201() throws Exception {
        mockMvc.perform(post("/api/orders").param("customerId", "cust-001"))
               .andExpect(status().isCreated())
               .andExpect(jsonPath("$.id").isNumber())
               .andExpect(jsonPath("$.customerId").value("cust-001"))
               .andExpect(jsonPath("$.status").value("PENDING"))
               .andExpect(jsonPath("$.totalAmount").value(0));
    }

    // -------------------------------------------------------------------------
    // Get order
    // -------------------------------------------------------------------------
    @Test
    void getOrder_notFound_returns404() throws Exception {
        mockMvc.perform(get("/api/orders/9999"))
               .andExpect(status().isNotFound());
    }

    @Test
    void getOrder_returnsCreatedOrder() throws Exception {
        Long id = createOrderAndGetId("cust-get");
        mockMvc.perform(get("/api/orders/{id}", id))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.id").value(id))
               .andExpect(jsonPath("$.customerId").value("cust-get"));
    }

    // -------------------------------------------------------------------------
    // Add item
    // -------------------------------------------------------------------------
    @Test
    void addItem_updatesTotal() throws Exception {
        Long id = createOrderAndGetId("cust-item");
        mockMvc.perform(post("/api/orders/{id}/items", id)
                       .contentType(MediaType.APPLICATION_JSON)
                       .content("""
                           {"productId":"p1","productName":"Widget","quantity":3,"unitPrice":10.00,"currency":"USD"}
                           """))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.items", hasSize(1)))
               .andExpect(jsonPath("$.totalAmount").value(30.00));
    }

    @Test
    void addItem_multipleItems_sumTotal() throws Exception {
        Long id = createOrderAndGetId("cust-multi");
        addItem(id, "p1", "Widget", 2, 10.00);
        mockMvc.perform(post("/api/orders/{id}/items", id)
                       .contentType(MediaType.APPLICATION_JSON)
                       .content("""
                           {"productId":"p2","productName":"Gadget","quantity":1,"unitPrice":25.00,"currency":"USD"}
                           """))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.items", hasSize(2)))
               .andExpect(jsonPath("$.totalAmount").value(45.00));
    }

    // -------------------------------------------------------------------------
    // Order lifecycle: PENDING → CONFIRMED → SHIPPED → DELIVERED
    // -------------------------------------------------------------------------
    @Test
    void confirmOrder_transitionsToConfirmed() throws Exception {
        Long id = createOrderAndGetId("cust-confirm");
        addItem(id, "p1", "Widget", 1, 9.99);
        mockMvc.perform(post("/api/orders/{id}/confirm", id))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    void confirmOrder_emptyOrder_returnsConflict() throws Exception {
        Long id = createOrderAndGetId("cust-empty");
        mockMvc.perform(post("/api/orders/{id}/confirm", id))
               .andExpect(status().isConflict());
    }

    @Test
    void fullOrderLifecycle_pendingToDelivered() throws Exception {
        Long id = createOrderAndGetId("cust-lifecycle");
        addItem(id, "p1", "Widget", 1, 50.00);

        // Confirm
        mockMvc.perform(post("/api/orders/{id}/confirm", id))
               .andExpect(jsonPath("$.status").value("CONFIRMED"));

        // Ship
        mockMvc.perform(post("/api/orders/{id}/ship", id))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.status").value("SHIPPED"));

        // Deliver
        mockMvc.perform(post("/api/orders/{id}/deliver", id))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.status").value("DELIVERED"));
    }

    // -------------------------------------------------------------------------
    // Cancel
    // -------------------------------------------------------------------------
    @Test
    void cancelOrder_transitionsToCancelled() throws Exception {
        Long id = createOrderAndGetId("cust-cancel");
        mockMvc.perform(post("/api/orders/{id}/cancel", id).param("reason", "Changed mind"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    void cancelDeliveredOrder_returnsConflict() throws Exception {
        Long id = createOrderAndGetId("cust-nocancel");
        addItem(id, "p1", "W", 1, 5.00);
        mockMvc.perform(post("/api/orders/{id}/confirm", id));
        mockMvc.perform(post("/api/orders/{id}/ship", id));
        mockMvc.perform(post("/api/orders/{id}/deliver", id));
        mockMvc.perform(post("/api/orders/{id}/cancel", id))
               .andExpect(status().isConflict());
    }

    // -------------------------------------------------------------------------
    // Find by customer
    // -------------------------------------------------------------------------
    @Test
    void findByCustomer_returnsOrders() throws Exception {
        createOrderAndGetId("cust-search");
        createOrderAndGetId("cust-search");
        mockMvc.perform(get("/api/orders/customer/cust-search"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(2))));
    }

    @Test
    void getAllOrders_returnsList() throws Exception {
        createOrderAndGetId("cust-all");
        mockMvc.perform(get("/api/orders"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$", isA(java.util.List.class)));
    }

    // -------------------------------------------------------------------------
    // Domain model unit tests (no Spring context)
    // -------------------------------------------------------------------------
    @Test
    void money_valueObject_addWorks() {
        com.ddd.domain.model.Money a = com.ddd.domain.model.Money.ofUsd(java.math.BigDecimal.valueOf(10));
        com.ddd.domain.model.Money b = com.ddd.domain.model.Money.ofUsd(java.math.BigDecimal.valueOf(5));
        com.ddd.domain.model.Money sum = a.add(b);
        assert sum.amount().compareTo(java.math.BigDecimal.valueOf(15)) == 0;
    }

    @Test
    void orderStatus_validTransitions() {
        com.ddd.domain.model.OrderStatus pending = com.ddd.domain.model.OrderStatus.PENDING;
        assert pending.canTransitionTo(com.ddd.domain.model.OrderStatus.CONFIRMED);
        assert !pending.canTransitionTo(com.ddd.domain.model.OrderStatus.DELIVERED);
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------
    private Long createOrderAndGetId(String customerId) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/orders").param("customerId", customerId))
                .andExpect(status().isCreated())
                .andReturn();
        Map<?, ?> body = objectMapper.readValue(result.getResponse().getContentAsString(), Map.class);
        return ((Number) body.get("id")).longValue();
    }

    private void addItem(Long orderId, String productId, String name, int qty, double price) throws Exception {
        mockMvc.perform(post("/api/orders/{id}/items", orderId)
                       .contentType(MediaType.APPLICATION_JSON)
                       .content(String.format(
                           "{\"productId\":\"%s\",\"productName\":\"%s\",\"quantity\":%d,\"unitPrice\":%.2f,\"currency\":\"USD\"}",
                           productId, name, qty, price)));
    }
}
