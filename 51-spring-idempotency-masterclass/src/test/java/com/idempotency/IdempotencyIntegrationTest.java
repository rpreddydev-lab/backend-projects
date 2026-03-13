package com.idempotency;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.idempotency.domain.IdempotencyRecordRepository;
import com.idempotency.domain.PaymentRepository;
import com.idempotency.dto.PaymentRequest;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Idempotency Integration Tests")
class IdempotencyIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired PaymentRepository paymentRepository;
    @Autowired IdempotencyRecordRepository idempotencyRepo;

    @BeforeEach
    void clearData() {
        idempotencyRepo.deleteAll();
        paymentRepository.deleteAll();
    }

    // ── Happy path ──────────────────────────────────────────────────────────

    @Test
    @DisplayName("POST /api/payments with Idempotency-Key — creates payment and returns 201")
    void processPayment_withIdempotencyKey_returns201() throws Exception {
        String key = UUID.randomUUID().toString();

        mockMvc.perform(post("/api/payments")
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(paymentJson("CUST-1", "99.99", "USD")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.customerId", is("CUST-1")))
                .andExpect(jsonPath("$.status", is("COMPLETED")));
    }

    @Test
    @DisplayName("POST /api/payments — missing Idempotency-Key returns 400")
    void processPayment_missingIdempotencyKey_returns400() throws Exception {
        mockMvc.perform(post("/api/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(paymentJson("CUST-1", "50.00", "EUR")))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /api/payments — validation error on blank customerId returns 400")
    void processPayment_blankCustomerId_returns400() throws Exception {
        PaymentRequest req = PaymentRequest.builder()
                .customerId("")
                .amount(new BigDecimal("10.00"))
                .currency("USD")
                .build();

        mockMvc.perform(post("/api/payments")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
    }

    // ── Idempotency Core ────────────────────────────────────────────────────

    @Test
    @DisplayName("Retrying with same Idempotency-Key returns 200 with same response, no duplicate payment")
    void processPayment_duplicateKey_returns200WithCachedResponse_noExtraPayment() throws Exception {
        String key = UUID.randomUUID().toString();
        String body = paymentJson("CUST-DUP", "75.00", "USD");

        // First request — creates payment
        MvcResult first = mockMvc.perform(post("/api/payments")
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();

        String firstBody = first.getResponse().getContentAsString();
        long firstId = objectMapper.readTree(firstBody).get("id").asLong();

        // Second request — same key, should return 200 + same body
        MvcResult second = mockMvc.perform(post("/api/payments")
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();

        String secondBody = second.getResponse().getContentAsString();
        long secondId = objectMapper.readTree(secondBody).get("id").asLong();

        // Same payment ID returned
        assertThat(firstId).isEqualTo(secondId);

        // Only ONE payment created in DB
        assertThat(paymentRepository.count()).isEqualTo(1);

        // Only ONE idempotency record in DB
        assertThat(idempotencyRepo.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("Different Idempotency-Keys create separate payments")
    void processPayment_differentKeys_createSeparatePayments() throws Exception {
        mockMvc.perform(post("/api/payments")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(paymentJson("CUST-A", "10.00", "USD")));

        mockMvc.perform(post("/api/payments")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(paymentJson("CUST-B", "20.00", "EUR")));

        assertThat(paymentRepository.count()).isEqualTo(2);
        assertThat(idempotencyRepo.count()).isEqualTo(2);
    }

    @Test
    @DisplayName("Idempotency record is persisted after first request")
    void processPayment_firstRequest_persistsIdempotencyRecord() throws Exception {
        String key = UUID.randomUUID().toString();
        mockMvc.perform(post("/api/payments")
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(paymentJson("CUST-X", "50.00", "GBP")))
                .andExpect(status().isCreated());

        var record = idempotencyRepo.findByIdempotencyKey(key);
        assertThat(record).isPresent();
        assertThat(record.get().getHttpStatus()).isEqualTo(201);
        assertThat(record.get().getResponseBody()).contains("CUST-X");
        assertThat(record.get().getExpiresAt()).isNotNull();
    }

    // ── GET ──────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /api/payments/{id} — returns payment by id")
    void getPaymentById_returnsPayment() throws Exception {
        String key = UUID.randomUUID().toString();
        MvcResult result = mockMvc.perform(post("/api/payments")
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(paymentJson("CUST-1", "99.99", "USD")))
                .andReturn();
        long id = objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/payments/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is((int) id)));
    }

    @Test
    @DisplayName("GET /api/payments/{id} — non-existent returns 404")
    void getPaymentById_nonExistent_returns404() throws Exception {
        mockMvc.perform(get("/api/payments/{id}", 9999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title", is("Payment Not Found")));
    }

    @Test
    @DisplayName("GET /api/payments — returns all payments")
    void getAllPayments_returnsAll() throws Exception {
        mockMvc.perform(post("/api/payments")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(paymentJson("CUST-1", "10.00", "USD")));
        mockMvc.perform(post("/api/payments")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(paymentJson("CUST-2", "20.00", "USD")));

        mockMvc.perform(get("/api/payments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    // ── Actuator ────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /actuator/health — returns UP")
    void actuatorHealth_returnsUp() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("UP")));
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private String paymentJson(String customerId, String amount, String currency) throws Exception {
        return objectMapper.writeValueAsString(PaymentRequest.builder()
                .customerId(customerId)
                .amount(new BigDecimal(amount))
                .currency(currency)
                .build());
    }
}
