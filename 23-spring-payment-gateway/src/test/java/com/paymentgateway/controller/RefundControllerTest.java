package com.paymentgateway.controller;

import com.paymentgateway.domain.RefundStatus;
import com.paymentgateway.dto.RefundRequest;
import com.paymentgateway.dto.RefundResponse;
import com.paymentgateway.exception.GlobalExceptionHandler;
import com.paymentgateway.exception.PaymentNotFoundException;
import com.paymentgateway.exception.PaymentStateException;
import com.paymentgateway.exception.RefundAmountExceededException;
import com.paymentgateway.service.RefundService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(RefundController.class)
@Import(GlobalExceptionHandler.class)
@ActiveProfiles("test")
@DisplayName("RefundController Tests")
class RefundControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;

    @MockBean RefundService refundService;

    @Test
    @DisplayName("POST /api/refunds — valid request returns 201")
    void refund_valid_returns201() throws Exception {
        RefundRequest request = new RefundRequest("pay-001", BigDecimal.valueOf(50.00), "Customer request");
        RefundResponse response = buildRefundResponse("ref-001", RefundStatus.SUCCEEDED);

        when(refundService.refund(any())).thenReturn(response);

        mockMvc.perform(post("/api/refunds")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value("ref-001"))
            .andExpect(jsonPath("$.status").value("SUCCEEDED"));
    }

    @Test
    @DisplayName("POST /api/refunds — payment not found returns 404")
    void refund_paymentNotFound_returns404() throws Exception {
        RefundRequest request = new RefundRequest("unknown", BigDecimal.valueOf(50.00), "test");
        when(refundService.refund(any())).thenThrow(new PaymentNotFoundException("Payment not found"));

        mockMvc.perform(post("/api/refunds")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("POST /api/refunds — exceeded amount returns 422")
    void refund_exceededAmount_returns422() throws Exception {
        RefundRequest request = new RefundRequest("pay-001", BigDecimal.valueOf(9999.00), "test");
        when(refundService.refund(any())).thenThrow(
            new RefundAmountExceededException("Refund exceeds available amount"));

        mockMvc.perform(post("/api/refunds")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isUnprocessableEntity());
    }

    @Test
    @DisplayName("POST /api/refunds — invalid payment state returns 422")
    void refund_invalidState_returns422() throws Exception {
        RefundRequest request = new RefundRequest("pay-001", BigDecimal.valueOf(50.00), "test");
        when(refundService.refund(any())).thenThrow(
            new PaymentStateException("Payment is not eligible for refund"));

        mockMvc.perform(post("/api/refunds")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isUnprocessableEntity());
    }

    @Test
    @DisplayName("GET /api/refunds/{id} — returns refund")
    void getRefund_found_returns200() throws Exception {
        RefundResponse response = buildRefundResponse("ref-001", RefundStatus.SUCCEEDED);
        when(refundService.getRefund("ref-001")).thenReturn(response);

        mockMvc.perform(get("/api/refunds/ref-001"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value("ref-001"));
    }

    @Test
    @DisplayName("GET /api/refunds/{id} — not found returns 404")
    void getRefund_notFound_returns404() throws Exception {
        when(refundService.getRefund("unknown"))
            .thenThrow(new PaymentNotFoundException("Refund not found"));

        mockMvc.perform(get("/api/refunds/unknown"))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/refunds/by-payment/{paymentId} — lists refunds")
    void getRefundsForPayment_returns200() throws Exception {
        when(refundService.getRefundsForPayment("pay-001"))
            .thenReturn(List.of(buildRefundResponse("ref-001", RefundStatus.SUCCEEDED)));

        mockMvc.perform(get("/api/refunds/by-payment/pay-001"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value("ref-001"));
    }

    private RefundResponse buildRefundResponse(String id, RefundStatus status) {
        return new RefundResponse(id, "pay-001", BigDecimal.valueOf(50.00), "USD",
            status, "MOCK-RE-ABC", "Test refund", Instant.now());
    }
}
