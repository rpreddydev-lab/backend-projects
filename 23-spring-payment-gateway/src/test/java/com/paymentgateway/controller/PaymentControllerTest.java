package com.paymentgateway.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paymentgateway.domain.*;
import com.paymentgateway.dto.*;
import com.paymentgateway.exception.GlobalExceptionHandler;
import com.paymentgateway.exception.PaymentNotFoundException;
import com.paymentgateway.exception.PaymentStateException;
import com.paymentgateway.service.AsyncPaymentService;
import com.paymentgateway.service.PaymentService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PaymentController.class)
@Import(GlobalExceptionHandler.class)
@ActiveProfiles("test")
@DisplayName("PaymentController Tests")
class PaymentControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;

    @MockBean PaymentService paymentService;
    @MockBean AsyncPaymentService asyncPaymentService;

    @Test
    @DisplayName("POST /api/payments — valid request returns 201")
    void initiatePayment_valid_returns201() throws Exception {
        PaymentRequest request = buildRequest("ORDER-001", null);
        PaymentResponse response = buildResponse("pay-001", PaymentStatus.PROCESSING);

        when(paymentService.initiatePayment(any())).thenReturn(response);

        mockMvc.perform(post("/api/payments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value("pay-001"))
            .andExpect(jsonPath("$.status").value("PROCESSING"));
    }

    @Test
    @DisplayName("POST /api/payments — invalid amount returns 400")
    void initiatePayment_invalidAmount_returns400() throws Exception {
        String badRequest = """
            {
              "amount": -10.00,
              "currency": "USD",
              "customerEmail": "test@test.com",
              "orderId": "ORDER-BAD"
            }
            """;

        mockMvc.perform(post("/api/payments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(badRequest))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.title").value("Validation Error"));
    }

    @Test
    @DisplayName("POST /api/payments — missing required fields returns 400")
    void initiatePayment_missingFields_returns400() throws Exception {
        String badRequest = """
            {
              "amount": 50.00
            }
            """;

        mockMvc.perform(post("/api/payments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(badRequest))
            .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /api/payments/async — returns 202 Accepted")
    void initiatePaymentAsync_returns202() throws Exception {
        PaymentRequest request = buildRequest("ORDER-ASYNC", null);

        mockMvc.perform(post("/api/payments/async")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isAccepted());
    }

    @Test
    @DisplayName("GET /api/payments/{id} — returns payment detail")
    void getPayment_found_returns200() throws Exception {
        PaymentDetailResponse detail = buildDetailResponse("pay-001");
        when(paymentService.getPaymentDetail("pay-001")).thenReturn(detail);

        mockMvc.perform(get("/api/payments/pay-001"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value("pay-001"))
            .andExpect(jsonPath("$.refunds").isArray());
    }

    @Test
    @DisplayName("GET /api/payments/{id} — not found returns 404")
    void getPayment_notFound_returns404() throws Exception {
        when(paymentService.getPaymentDetail("unknown"))
            .thenThrow(new PaymentNotFoundException("Payment not found: unknown"));

        mockMvc.perform(get("/api/payments/unknown"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.title").value("Payment Not Found"));
    }

    @Test
    @DisplayName("GET /api/payments — returns paginated list")
    void listPayments_returnsPage() throws Exception {
        PaymentResponse response = buildResponse("pay-001", PaymentStatus.COMPLETED);
        when(paymentService.listPayments(any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of(response)));

        mockMvc.perform(get("/api/payments"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].id").value("pay-001"));
    }

    @Test
    @DisplayName("GET /api/payments?status=FAILED — filters by status")
    void listPayments_filterByStatus_returnsFiltered() throws Exception {
        PaymentResponse response = buildResponse("pay-failed-1", PaymentStatus.FAILED);
        when(paymentService.listByStatus(eq(PaymentStatus.FAILED), any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of(response)));

        mockMvc.perform(get("/api/payments?status=FAILED"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].status").value("FAILED"));
    }

    @Test
    @DisplayName("POST /api/payments/{id}/capture — captures authorized payment")
    void capturePayment_success_returns200() throws Exception {
        PaymentResponse response = buildResponse("pay-001", PaymentStatus.CAPTURED);
        when(paymentService.capturePayment("pay-001")).thenReturn(response);

        mockMvc.perform(post("/api/payments/pay-001/capture"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("CAPTURED"));
    }

    @Test
    @DisplayName("POST /api/payments/{id}/cancel — cancels payment")
    void cancelPayment_success_returns200() throws Exception {
        PaymentResponse response = buildResponse("pay-001", PaymentStatus.CANCELLED);
        when(paymentService.cancelPayment("pay-001")).thenReturn(response);

        mockMvc.perform(post("/api/payments/pay-001/cancel"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    @DisplayName("POST /api/payments/{id}/cancel — invalid state returns 422")
    void cancelPayment_invalidState_returns422() throws Exception {
        when(paymentService.cancelPayment("pay-completed"))
            .thenThrow(new PaymentStateException("Cannot cancel COMPLETED payment"));

        mockMvc.perform(post("/api/payments/pay-completed/cancel"))
            .andExpect(status().isUnprocessableEntity());
    }

    @Test
    @DisplayName("POST /api/payments/{id}/retry — retries failed payment")
    void retryPayment_success_returns200() throws Exception {
        PaymentResponse response = buildResponse("pay-001", PaymentStatus.PROCESSING);
        when(paymentService.retryPayment("pay-001")).thenReturn(response);

        mockMvc.perform(post("/api/payments/pay-001/retry"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PROCESSING"));
    }

    @Test
    @DisplayName("GET /api/payments/stats — returns stats")
    void getStats_returns200() throws Exception {
        PaymentStatsDto stats = new PaymentStatsDto(100L, 10L,
            BigDecimal.valueOf(5000), BigDecimal.valueOf(200),
            Map.of("COMPLETED", 80L, "FAILED", 10L),
            Map.of("MOCK", 100L), 3L);

        when(paymentService.getStats()).thenReturn(stats);

        mockMvc.perform(get("/api/payments/stats"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalPayments").value(100))
            .andExpect(jsonPath("$.todayPayments").value(10));
    }

    // ---- Helpers ----

    private PaymentRequest buildRequest(String orderId, String idempotencyKey) {
        return new PaymentRequest(
            BigDecimal.valueOf(150.00), "USD", "customer@test.com",
            "Test Customer", null, "Test payment", orderId,
            PaymentMethod.CREDIT_CARD, idempotencyKey, null, null
        );
    }

    private PaymentResponse buildResponse(String id, PaymentStatus status) {
        return new PaymentResponse(
            id, BigDecimal.valueOf(150.00), "USD", status,
            PaymentProvider.MOCK, PaymentMethod.CREDIT_CARD,
            "MOCK-PI-001", "mock_secret", "ORDER-001",
            "customer@test.com", null, BigDecimal.ZERO, null,
            Instant.now()
        );
    }

    private PaymentDetailResponse buildDetailResponse(String id) {
        return new PaymentDetailResponse(
            id, BigDecimal.valueOf(150.00), "USD", PaymentStatus.COMPLETED,
            PaymentProvider.MOCK, PaymentMethod.CREDIT_CARD,
            "MOCK-PI-001", "mock_secret", "ORDER-001",
            "customer@test.com", "Test Customer", null, "Test payment",
            null, BigDecimal.ZERO, 1, null, null,
            null, null, Instant.now(), null,
            Instant.now(), Instant.now(),
            List.of()
        );
    }
}
