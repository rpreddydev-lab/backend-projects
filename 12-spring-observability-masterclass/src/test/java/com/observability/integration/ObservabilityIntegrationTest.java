package com.observability.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.observability.controller.OrderController.CreateOrderRequest;
import com.observability.entity.Order;
import com.observability.repository.OrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ObservabilityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private OrderRepository orderRepository;

    @BeforeEach
    void clearDb() {
        orderRepository.deleteAll();
    }

    // ── CREATE ────────────────────────────────────────────────────────────────

    @Test
    void createOrder_returns201WithOrder() throws Exception {
        var req = new CreateOrderRequest("Widget", 2, 49.99, "cust-001");

        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.product").value("Widget"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.id").isNumber());
    }

    // ── FULL LIFECYCLE: create → process → complete ───────────────────────────

    @Test
    void fullOrderLifecycle_createProcessComplete() throws Exception {
        // 1. Create
        var req = new CreateOrderRequest("Gadget", 1, 199.0, "cust-002");
        MvcResult createResult = mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();

        Order created = objectMapper.readValue(
                createResult.getResponse().getContentAsString(), Order.class);
        Long id = created.getId();

        // 2. Process
        mockMvc.perform(post("/api/orders/{id}/process", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PROCESSING"));

        // 3. Complete
        mockMvc.perform(post("/api/orders/{id}/complete", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        // Verify DB
        Order completed = orderRepository.findById(id).orElseThrow();
        assertThat(completed.getStatus()).isEqualTo(Order.Status.COMPLETED);
    }

    // ── CANCEL ────────────────────────────────────────────────────────────────

    @Test
    void cancelOrder_updatesCancelledStatus() throws Exception {
        var req = new CreateOrderRequest("Thing", 3, 75.0, "cust-003");
        MvcResult createResult = mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();
        Long id = objectMapper.readValue(createResult.getResponse().getContentAsString(), Order.class).getId();

        mockMvc.perform(post("/api/orders/{id}/cancel", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    // ── GET ───────────────────────────────────────────────────────────────────

    @Test
    void getOrder_returnsCorrectOrder() throws Exception {
        var req = new CreateOrderRequest("Doohickey", 1, 25.0, "cust-004");
        MvcResult createResult = mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();
        Long id = objectMapper.readValue(createResult.getResponse().getContentAsString(), Order.class).getId();

        mockMvc.perform(get("/api/orders/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.product").value("Doohickey"));
    }

    @Test
    void getOrder_notFound_returns404() throws Exception {
        mockMvc.perform(get("/api/orders/99999"))
                .andExpect(status().isNotFound());
    }

    // ── LIST BY STATUS ────────────────────────────────────────────────────────

    @Test
    void listOrdersByStatus_filtersCorrectly() throws Exception {
        // Create 2 pending, 1 cancelled
        for (int i = 0; i < 2; i++) {
            mockMvc.perform(post("/api/orders")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(
                                    new CreateOrderRequest("P" + i, 1, 10.0, "c"))))
                    .andExpect(status().isCreated());
        }
        MvcResult r = mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CreateOrderRequest("Cancel", 1, 5.0, "c"))))
                .andExpect(status().isCreated()).andReturn();
        Long cancelId = objectMapper.readValue(r.getResponse().getContentAsString(), Order.class).getId();
        mockMvc.perform(post("/api/orders/{id}/cancel", cancelId));

        mockMvc.perform(get("/api/orders?status=PENDING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    // ── STATS ─────────────────────────────────────────────────────────────────

    @Test
    void statsEndpoint_returnsAggregatedData() throws Exception {
        // Create 2 orders, complete one
        MvcResult r1 = mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CreateOrderRequest("A", 1, 100.0, "c1"))))
                .andExpect(status().isCreated()).andReturn();
        Long id1 = objectMapper.readValue(r1.getResponse().getContentAsString(), Order.class).getId();

        mockMvc.perform(post("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(
                        new CreateOrderRequest("B", 1, 50.0, "c2"))));

        // lifecycle: process then complete
        mockMvc.perform(post("/api/orders/{id}/process", id1));
        mockMvc.perform(post("/api/orders/{id}/complete", id1));

        mockMvc.perform(get("/api/orders/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").isNumber())
                .andExpect(jsonPath("$.completed").isNumber())
                .andExpect(jsonPath("$.totalRevenue").isNumber());
    }

    // ── DELETE ────────────────────────────────────────────────────────────────

    @Test
    void deleteOrder_returns204() throws Exception {
        MvcResult r = mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CreateOrderRequest("Del", 1, 1.0, "c"))))
                .andExpect(status().isCreated()).andReturn();
        Long id = objectMapper.readValue(r.getResponse().getContentAsString(), Order.class).getId();

        mockMvc.perform(delete("/api/orders/{id}", id))
                .andExpect(status().isNoContent());

        assertThat(orderRepository.findById(id)).isEmpty();
    }

    // ── ACTUATOR HEALTH ───────────────────────────────────────────────────────

    @Test
    void actuatorHealth_returnsUp() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void actuatorHealth_orderQueue_returnsDetails() throws Exception {
        mockMvc.perform(get("/actuator/health/orderQueue"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").exists());
    }

    // ── ACTUATOR METRICS ──────────────────────────────────────────────────────

    @Test
    void metricsEndpoint_exposesOrderMetrics() throws Exception {
        // Create an order to ensure the counter exists
        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CreateOrderRequest("MetricTest", 1, 99.0, "c"))))
                .andExpect(status().isCreated());

        // Verify the orders.created.total metric is registered and > 0
        String body = mockMvc.perform(get("/actuator/metrics/orders.created.total"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("orders.created.total"))
                .andReturn().getResponse().getContentAsString();

        double value = com.jayway.jsonpath.JsonPath.read(body, "$.measurements[0].value");
        assertThat(value).isGreaterThanOrEqualTo(1.0);
    }
}
