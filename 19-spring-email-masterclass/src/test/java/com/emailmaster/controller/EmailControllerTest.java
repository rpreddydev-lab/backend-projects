package com.emailmaster.controller;

import com.emailmaster.domain.EmailStatus;
import com.emailmaster.domain.EmailType;
import com.emailmaster.dto.*;
import com.emailmaster.exception.EmailNotFoundException;
import com.emailmaster.service.AsyncEmailService;
import com.emailmaster.service.EmailService;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({EmailController.class, EmailAuditController.class})
@DisplayName("Email controller tests (MockMvc)")
class EmailControllerTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;

    @MockBean EmailService emailService;
    @MockBean AsyncEmailService asyncEmailService;

    // ── POST /api/emails/send ───────────────────────────────────────────────

    @Test
    @DisplayName("POST /send plain-text: returns 201 with SENT status")
    void sendPlainText_returns201() throws Exception {
        EmailResponse resp = EmailResponse.sent("id-1", "user@example.com",
                                                "Hello", EmailType.PLAIN_TEXT, "corr-1");
        when(emailService.sendSimple(any())).thenReturn(resp);

        SimpleEmailRequest req = new SimpleEmailRequest(
            "user@example.com", null, null, null,
            "Hello", "World", false, EmailType.PLAIN_TEXT, "corr-1");

        mvc.perform(post("/api/emails/send")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(req)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("SENT"))
            .andExpect(jsonPath("$.recipient").value("user@example.com"))
            .andExpect(jsonPath("$.correlationId").value("corr-1"));
    }

    @Test
    @DisplayName("POST /send: missing 'to' returns 422 validation error")
    void sendPlainText_missingTo_returns422() throws Exception {
        String json = "{\"subject\":\"Hi\",\"body\":\"test\"}";
        mvc.perform(post("/api/emails/send")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
            .andExpect(status().isUnprocessableEntity());
    }

    // ── POST /api/emails/send-async ─────────────────────────────────────────

    @Test
    @DisplayName("POST /send-async: returns 202 Accepted")
    void sendAsync_returns202() throws Exception {
        when(asyncEmailService.sendSimpleAsync(any()))
            .thenReturn(CompletableFuture.completedFuture(
                EmailResponse.accepted("q", "u@x.com", "S", EmailType.PLAIN_TEXT, null)));

        SimpleEmailRequest req = new SimpleEmailRequest(
            "u@x.com", null, null, null, "S", "B", false, EmailType.PLAIN_TEXT, null);

        mvc.perform(post("/api/emails/send-async")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(req)))
            .andExpect(status().isAccepted());
    }

    // ── POST /api/emails/send-template ──────────────────────────────────────

    @Test
    @DisplayName("POST /send-template: returns 201 with SENT")
    void sendTemplate_returns201() throws Exception {
        EmailResponse resp = EmailResponse.sent("id-2", "t@x.com",
                                                "Welcome!", null, null);
        when(emailService.sendTemplate(any())).thenReturn(resp);

        TemplateEmailRequest req = new TemplateEmailRequest(
            "t@x.com", null, null, null, "Welcome!", "welcome",
            Map.of("name", "Eve", "baseUrl", "http://localhost", "token", "tok"),
            null);

        mvc.perform(post("/api/emails/send-template")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(req)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("SENT"));
    }

    // ── GET /api/emails/{id}/status ─────────────────────────────────────────

    @Test
    @DisplayName("GET /api/emails/{id}/status: returns 200 with status DTO")
    void getStatus_returns200() throws Exception {
        EmailStatusDto dto = new EmailStatusDto("id-1", "u@x.com", null,
            "Sub", EmailType.PLAIN_TEXT, EmailStatus.SENT,
            1, 3, null, Instant.now(), null, null, "corr", false,
            Instant.now(), Instant.now());
        when(emailService.getStatus("id-1")).thenReturn(dto);

        mvc.perform(get("/api/emails/id-1/status"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("SENT"))
            .andExpect(jsonPath("$.id").value("id-1"));
    }

    @Test
    @DisplayName("GET /api/emails/{id}/status: returns 404 for unknown id")
    void getStatus_notFound_returns404() throws Exception {
        when(emailService.getStatus("missing")).thenThrow(new EmailNotFoundException("missing"));

        mvc.perform(get("/api/emails/missing/status"))
            .andExpect(status().isNotFound());
    }

    // ── GET /api/emails ─────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /api/emails: returns paginated list")
    void listAll_returnsPaginatedResults() throws Exception {
        EmailStatusDto dto = new EmailStatusDto("id-1", "u@x.com", null,
            "Sub", EmailType.HTML, EmailStatus.SENT,
            1, 3, null, Instant.now(), null, null, null, false,
            Instant.now(), Instant.now());
        when(emailService.listAll(any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of(dto)));

        mvc.perform(get("/api/emails"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].id").value("id-1"));
    }

    // ── GET /api/emails/stats ───────────────────────────────────────────────

    @Test
    @DisplayName("GET /api/emails/stats: returns stats DTO")
    void getStats_returns200() throws Exception {
        EmailStatsDto stats = new EmailStatsDto(10L, 8L, 1L, 1L, 0L, 5L, Map.of("SENT", 8L));
        when(emailService.getStats()).thenReturn(stats);

        mvc.perform(get("/api/emails/stats"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalEmails").value(10))
            .andExpect(jsonPath("$.sentCount").value(8));
    }

    // ── POST /api/emails/{id}/retry ─────────────────────────────────────────

    @Test
    @DisplayName("POST /api/emails/{id}/retry: returns 200 on success")
    void retry_returns200() throws Exception {
        EmailResponse resp = EmailResponse.sent("id-3", "r@x.com", "Retry", EmailType.PLAIN_TEXT, null);
        when(emailService.retryFailed("id-3")).thenReturn(resp);

        mvc.perform(post("/api/emails/id-3/retry"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("SENT"));
    }
}
