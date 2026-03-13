package com.smsmaster.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smsmaster.domain.SmsProvider;
import com.smsmaster.domain.SmsStatus;
import com.smsmaster.domain.SmsType;
import com.smsmaster.dto.*;
import com.smsmaster.exception.SmsNotFoundException;
import com.smsmaster.service.AsyncSmsService;
import com.smsmaster.service.SmsService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({SmsController.class, SmsAuditController.class})
@DisplayName("SMS controller tests (MockMvc)")
class SmsControllerTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;

    @MockBean SmsService smsService;
    @MockBean AsyncSmsService asyncSmsService;

    // ── POST /api/sms/send ──────────────────────────────────────────────────

    @Test
    @DisplayName("POST /send: returns 201 with SENT status")
    void sendSms_returns201() throws Exception {
        SmsResponse resp = SmsResponse.sent("id-1", "+14155552671", "Hello",
            SmsType.TRANSACTIONAL, SmsProvider.MOCK, "MOCK-001", "corr-1");
        when(smsService.sendSms(any())).thenReturn(resp);

        SendSmsRequest req = new SendSmsRequest(
            "+14155552671", null, "Hello", SmsType.TRANSACTIONAL, "corr-1");

        mvc.perform(post("/api/sms/send")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(req)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("SENT"))
            .andExpect(jsonPath("$.toNumber").value("+14155552671"))
            .andExpect(jsonPath("$.providerMessageId").value("MOCK-001"));
    }

    @Test
    @DisplayName("POST /send: invalid E.164 number returns 422")
    void sendSms_invalidNumber_returns422() throws Exception {
        String json = "{\"to\":\"not-a-number\",\"body\":\"Test\"}";
        mvc.perform(post("/api/sms/send")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
            .andExpect(status().isUnprocessableEntity());
    }

    @Test
    @DisplayName("POST /send: missing body returns 422")
    void sendSms_missingBody_returns422() throws Exception {
        String json = "{\"to\":\"+14155552671\"}";
        mvc.perform(post("/api/sms/send")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
            .andExpect(status().isUnprocessableEntity());
    }

    // ── POST /api/sms/send-async ────────────────────────────────────────────

    @Test
    @DisplayName("POST /send-async: returns 202 Accepted")
    void sendAsync_returns202() throws Exception {
        when(asyncSmsService.sendSmsAsync(any()))
            .thenReturn(CompletableFuture.completedFuture(
                SmsResponse.accepted("q", "+14155552671", "Hi",
                                      SmsType.TRANSACTIONAL, SmsProvider.MOCK, null)));

        SendSmsRequest req = new SendSmsRequest(
            "+14155552671", null, "Hi", SmsType.TRANSACTIONAL, null);

        mvc.perform(post("/api/sms/send-async")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(req)))
            .andExpect(status().isAccepted());
    }

    // ── POST /api/sms/send-bulk ─────────────────────────────────────────────

    @Test
    @DisplayName("POST /send-bulk: returns 201 with list of responses")
    void sendBulk_returns201() throws Exception {
        List<SmsResponse> responses = List.of(
            SmsResponse.sent("id-1", "+14151111111", "Hi", SmsType.BULK, SmsProvider.MOCK, "M1", null),
            SmsResponse.sent("id-2", "+14152222222", "Hi", SmsType.BULK, SmsProvider.MOCK, "M2", null)
        );
        when(smsService.sendBulk(any())).thenReturn(responses);

        BulkSmsRequest req = new BulkSmsRequest(List.of(
            new SendSmsRequest("+14151111111", null, "Hi", SmsType.BULK, null),
            new SendSmsRequest("+14152222222", null, "Hi", SmsType.BULK, null)
        ));

        mvc.perform(post("/api/sms/send-bulk")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(req)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.length()").value(2));
    }

    // ── POST /api/sms/otp/send ──────────────────────────────────────────────

    @Test
    @DisplayName("POST /otp/send: returns 201 with OTP type")
    void sendOtp_returns201() throws Exception {
        SmsResponse resp = SmsResponse.sent("id-otp", "+14155552671", "Your code is 123456",
            SmsType.OTP, SmsProvider.MOCK, "MOCK-OTP", null);
        when(smsService.sendOtp(any())).thenReturn(resp);

        OtpRequest req = new OtpRequest("+14155552671", null);

        mvc.perform(post("/api/sms/otp/send")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(req)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.smsType").value("OTP"));
    }

    // ── POST /api/sms/otp/verify ────────────────────────────────────────────

    @Test
    @DisplayName("POST /otp/verify: returns valid=true on match")
    void verifyOtp_valid_returnsTrue() throws Exception {
        when(smsService.verifyOtp(any())).thenReturn(true);

        OtpVerifyRequest req = new OtpVerifyRequest("+14155552671", "123456");

        mvc.perform(post("/api/sms/otp/verify")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(req)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.valid").value(true));
    }

    @Test
    @DisplayName("POST /otp/verify: returns valid=false on mismatch")
    void verifyOtp_invalid_returnsFalse() throws Exception {
        when(smsService.verifyOtp(any())).thenReturn(false);

        OtpVerifyRequest req = new OtpVerifyRequest("+14155552671", "000000");

        mvc.perform(post("/api/sms/otp/verify")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(req)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.valid").value(false));
    }

    // ── GET /api/sms/{id}/status ────────────────────────────────────────────

    @Test
    @DisplayName("GET /{id}/status: returns 200 with status DTO")
    void getStatus_returns200() throws Exception {
        SmsStatusDto dto = new SmsStatusDto("id-1", "+14155552671", null, "Hello",
            SmsType.TRANSACTIONAL, SmsStatus.SENT, SmsProvider.MOCK, "MOCK-001",
            1, 3, null, Instant.now(), null, null, "corr",
            Instant.now(), Instant.now());
        when(smsService.getStatus("id-1")).thenReturn(dto);

        mvc.perform(get("/api/sms/id-1/status"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("SENT"))
            .andExpect(jsonPath("$.id").value("id-1"));
    }

    @Test
    @DisplayName("GET /{id}/status: returns 404 for unknown id")
    void getStatus_notFound_returns404() throws Exception {
        when(smsService.getStatus("missing")).thenThrow(new SmsNotFoundException("missing"));

        mvc.perform(get("/api/sms/missing/status"))
            .andExpect(status().isNotFound());
    }

    // ── GET /api/sms ────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /api/sms: returns paginated list")
    void listAll_returnsPaginatedResults() throws Exception {
        SmsStatusDto dto = new SmsStatusDto("id-1", "+14155552671", null, "Test",
            SmsType.TRANSACTIONAL, SmsStatus.SENT, SmsProvider.MOCK, null,
            1, 3, null, Instant.now(), null, null, null,
            Instant.now(), Instant.now());
        when(smsService.listAll(any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of(dto)));

        mvc.perform(get("/api/sms"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].id").value("id-1"));
    }

    // ── GET /api/sms/stats ──────────────────────────────────────────────────

    @Test
    @DisplayName("GET /stats: returns stats DTO")
    void getStats_returns200() throws Exception {
        SmsStatsDto stats = new SmsStatsDto(
            100L, 90L, 85L, 5L, 5L, 0L, 40L,
            Map.of("SENT", 90L), Map.of("MOCK", 100L));
        when(smsService.getStats()).thenReturn(stats);

        mvc.perform(get("/api/sms/stats"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalMessages").value(100))
            .andExpect(jsonPath("$.sentCount").value(90));
    }

    // ── POST /api/sms/{id}/retry ────────────────────────────────────────────

    @Test
    @DisplayName("POST /{id}/retry: returns 200 on success")
    void retry_returns200() throws Exception {
        SmsResponse resp = SmsResponse.sent("id-3", "+14155552671", "Retry",
            SmsType.TRANSACTIONAL, SmsProvider.MOCK, "MOCK-RETRY", null);
        when(smsService.retryFailed("id-3")).thenReturn(resp);

        mvc.perform(post("/api/sms/id-3/retry"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("SENT"));
    }
}
