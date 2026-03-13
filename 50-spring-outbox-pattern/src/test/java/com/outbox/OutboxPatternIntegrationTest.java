package com.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.outbox.domain.OutboxEventRepository;
import com.outbox.service.OutboxEventPoller;
import com.outbox.domain.OrderRepository;
import com.outbox.dto.PlaceOrderRequest;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Outbox Pattern Integration Tests")
class OutboxPatternIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired OrderRepository orderRepository;
    @Autowired OutboxEventRepository outboxEventRepository;
    @Autowired OutboxEventPoller outboxEventPoller;

    @BeforeEach
    void clearData() {
        outboxEventRepository.deleteAll();
        orderRepository.deleteAll();
    }

    // ── Order CRUD ──────────────────────────────────────────────────────────

    @Test
    @DisplayName("POST /api/orders — places order and returns 201")
    void placeOrder_validRequest_returns201() throws Exception {
        PlaceOrderRequest req = PlaceOrderRequest.builder()
                .customerId("CUST-001")
                .productId("PROD-42")
                .quantity(3)
                .build();

        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.customerId", is("CUST-001")))
                .andExpect(jsonPath("$.status", is("PENDING")));
    }

    @Test
    @DisplayName("POST /api/orders — blank customerId returns 400")
    void placeOrder_blankCustomerId_returns400() throws Exception {
        PlaceOrderRequest req = PlaceOrderRequest.builder()
                .customerId("")
                .productId("PROD-1")
                .quantity(1)
                .build();

        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title", is("Validation Error")));
    }

    @Test
    @DisplayName("POST /api/orders — quantity zero returns 400")
    void placeOrder_quantityZero_returns400() throws Exception {
        PlaceOrderRequest req = PlaceOrderRequest.builder()
                .customerId("CUST-001")
                .productId("PROD-1")
                .quantity(0)
                .build();

        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /api/orders/{id} — returns order")
    void getOrderById_existingId_returnsOrder() throws Exception {
        Long id = placeOrderAndGetId("CUST-001", "PROD-1", 2);

        mockMvc.perform(get("/api/orders/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerId", is("CUST-001")));
    }

    @Test
    @DisplayName("GET /api/orders/{id} — non-existent id returns 404")
    void getOrderById_nonExistentId_returns404() throws Exception {
        mockMvc.perform(get("/api/orders/{id}", 9999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title", is("Order Not Found")));
    }

    @Test
    @DisplayName("GET /api/orders — returns all orders")
    void getAllOrders_returnsAll() throws Exception {
        placeOrderAndGetId("CUST-001", "PROD-1", 1);
        placeOrderAndGetId("CUST-002", "PROD-2", 5);

        mockMvc.perform(get("/api/orders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    @DisplayName("POST /api/orders/{id}/cancel — cancels order")
    void cancelOrder_existingId_returnsCANCELLED() throws Exception {
        Long id = placeOrderAndGetId("CUST-001", "PROD-1", 1);

        mockMvc.perform(post("/api/orders/{id}/cancel", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("CANCELLED")));
    }

    @Test
    @DisplayName("POST /api/orders/{id}/cancel — non-existent id returns 404")
    void cancelOrder_nonExistentId_returns404() throws Exception {
        mockMvc.perform(post("/api/orders/{id}/cancel", 9999L))
                .andExpect(status().isNotFound());
    }

    // ── Outbox Pattern Core ─────────────────────────────────────────────────

    @Test
    @DisplayName("Placing an order atomically creates an outbox event")
    void placeOrder_createsOutboxEvent_atomically() throws Exception {
        long eventsBefore = outboxEventRepository.count();

        placeOrderAndGetId("CUST-001", "PROD-1", 2);

        long eventsAfter = outboxEventRepository.count();
        assertThat(eventsAfter).isEqualTo(eventsBefore + 1);

        var events = outboxEventRepository.findAll();
        var event = events.stream()
                .filter(e -> "ORDER_PLACED".equals(e.getEventType()))
                .findFirst();
        assertThat(event).isPresent();
        assertThat(event.get().getAggregateType()).isEqualTo("Order");
        assertThat(event.get().isProcessed()).isFalse();
        assertThat(event.get().getPayload()).contains("PENDING");
    }

    @Test
    @DisplayName("Cancelling an order creates an ORDER_CANCELLED outbox event")
    void cancelOrder_createsOutboxEvent() throws Exception {
        Long id = placeOrderAndGetId("CUST-001", "PROD-1", 1);
        outboxEventRepository.deleteAll(); // clear the ORDER_PLACED event

        mockMvc.perform(post("/api/orders/{id}/cancel", id))
                .andExpect(status().isOk());

        var events = outboxEventRepository.findAll();
        assertThat(events).hasSize(1);
        assertThat(events.get(0).getEventType()).isEqualTo("ORDER_CANCELLED");
        assertThat(events.get(0).isProcessed()).isFalse();
    }

    @Test
    @DisplayName("GET /api/orders/outbox/pending-count — returns count of unprocessed events")
    void pendingOutboxCount_returnsCorrectCount() throws Exception {
        placeOrderAndGetId("CUST-001", "PROD-1", 1);
        placeOrderAndGetId("CUST-002", "PROD-2", 2);

        mockMvc.perform(get("/api/orders/outbox/pending-count"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pendingEvents", greaterThanOrEqualTo(2)));
    }

    // ── Poller behaviour ──────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Poller marks unprocessed events as processed=true")
    void poller_marksEventsProcessed() throws Exception {
        placeOrderAndGetId("CUST-POLL", "PROD-POLL", 1);

        var eventsBefore = outboxEventRepository.findByProcessedFalseOrderByCreatedAtAsc();
        assertThat(eventsBefore).isNotEmpty();

        // Invoke the poller directly (avoids waiting for the 5-second scheduler)
        outboxEventPoller.pollAndPublish();

        var eventsAfter = outboxEventRepository.findByProcessedFalseOrderByCreatedAtAsc();
        assertThat(eventsAfter).isEmpty();

        var processed = outboxEventRepository.findAll();
        assertThat(processed).allMatch(e -> e.isProcessed());
        assertThat(processed).allMatch(e -> e.getProcessedAt() != null);
    }

    @Test
    @DisplayName("Cancelling an already-cancelled order does NOT emit a duplicate event")
    void cancelOrder_alreadyCancelled_doesNotEmitDuplicateEvent() throws Exception {
        Long id = placeOrderAndGetId("CUST-DUPE", "PROD-DUPE", 1);
        outboxEventRepository.deleteAll();

        // First cancel
        mockMvc.perform(post("/api/orders/{id}/cancel", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        long countAfterFirstCancel = outboxEventRepository.countByProcessedFalse();
        assertThat(countAfterFirstCancel).isEqualTo(1);

        // Second cancel on same order — should be idempotent
        mockMvc.perform(post("/api/orders/{id}/cancel", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        long countAfterSecondCancel = outboxEventRepository.countByProcessedFalse();
        assertThat(countAfterSecondCancel).isEqualTo(1); // no second event emitted
    }

    // ── Actuator ────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /actuator/health — returns UP")
    void actuatorHealth_returnsUp() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("UP")));
    }

    // ── Helpers ─────────────────────────────────────────────────────────────────

    private Long placeOrderAndGetId(String customerId, String productId, int quantity) throws Exception {
        PlaceOrderRequest req = PlaceOrderRequest.builder()
                .customerId(customerId)
                .productId(productId)
                .quantity(quantity)
                .build();
        String response = mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("id").asLong();
    }
}
