package com.eventsourcing;

import com.eventsourcing.dto.AccountResponse;
import com.eventsourcing.dto.MoneyRequest;
import com.eventsourcing.dto.OpenAccountRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration tests for Event Sourcing — Account aggregate.
 *
 * <p>Demonstrates:</p>
 * <ul>
 *   <li>Account opening emits ACCOUNT_OPENED event</li>
 *   <li>Deposit/withdraw emit events and update balance</li>
 *   <li>Full event history shows complete audit trail</li>
 *   <li>Aggregate rehydration from events</li>
 *   <li>Business rule enforcement (insufficient funds, closed account)</li>
 *   <li>Projection (fast read-model) stays in sync</li>
 * </ul>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class EventSourcingIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;

    private static String accountId;

    @Test
    @Order(1)
    @DisplayName("Application context loads")
    void contextLoads() {
        assertThat(mockMvc).isNotNull();
    }

    // ──────────────────────────────────────────────────────────────
    // Open account
    // ──────────────────────────────────────────────────────────────

    @Test
    @Order(2)
    @DisplayName("POST /api/accounts — opens account, emits ACCOUNT_OPENED event, returns 201")
    void openAccount_validRequest_returns201() throws Exception {
        OpenAccountRequest req = new OpenAccountRequest("Alice Smith", new BigDecimal("500.00"));

        MvcResult result = mockMvc.perform(post("/api/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.ownerName").value("Alice Smith"))
                .andExpect(jsonPath("$.balance").value(500.00))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.version").value(1))
                .andReturn();

        AccountResponse resp = objectMapper.readValue(
                result.getResponse().getContentAsString(), AccountResponse.class);
        accountId = resp.getId();
        assertThat(accountId).isNotBlank();
    }

    @Test
    @Order(3)
    @DisplayName("POST /api/accounts — missing ownerName returns 400")
    void openAccount_missingOwnerName_returns400() throws Exception {
        OpenAccountRequest req = new OpenAccountRequest("", new BigDecimal("100.00"));
        mockMvc.perform(post("/api/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @Order(4)
    @DisplayName("POST /api/accounts — negative initial deposit returns 400")
    void openAccount_negativeDeposit_returns400() throws Exception {
        OpenAccountRequest req = new OpenAccountRequest("Bob", new BigDecimal("-50.00"));
        mockMvc.perform(post("/api/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
    }

    // ──────────────────────────────────────────────────────────────
    // Get account from projection
    // ──────────────────────────────────────────────────────────────

    @Test
    @Order(5)
    @DisplayName("GET /api/accounts/{id} — returns current projection")
    void getAccount_existingAccount_returnsProjection() throws Exception {
        mockMvc.perform(get("/api/accounts/" + accountId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(accountId))
                .andExpect(jsonPath("$.balance").value(500.00))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    @Order(6)
    @DisplayName("GET /api/accounts/{id} — non-existent account returns 404")
    void getAccount_nonExistent_returns404() throws Exception {
        mockMvc.perform(get("/api/accounts/non-existent-id-12345"))
                .andExpect(status().isNotFound());
    }

    // ──────────────────────────────────────────────────────────────
    // Deposit
    // ──────────────────────────────────────────────────────────────

    @Test
    @Order(7)
    @DisplayName("POST /api/accounts/{id}/deposit — emits MONEY_DEPOSITED, updates balance")
    void deposit_validAmount_updatesBalance() throws Exception {
        MoneyRequest req = new MoneyRequest(new BigDecimal("200.00"), "Salary");

        mockMvc.perform(post("/api/accounts/" + accountId + "/deposit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(700.00))
                .andExpect(jsonPath("$.version").value(2));
    }

    @Test
    @Order(8)
    @DisplayName("POST /api/accounts/{id}/deposit — second deposit accumulates correctly")
    void deposit_secondDeposit_accumulatesBalance() throws Exception {
        MoneyRequest req = new MoneyRequest(new BigDecimal("50.00"), "Bonus");

        mockMvc.perform(post("/api/accounts/" + accountId + "/deposit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(750.00))
                .andExpect(jsonPath("$.version").value(3));
    }

    // ──────────────────────────────────────────────────────────────
    // Withdraw
    // ──────────────────────────────────────────────────────────────

    @Test
    @Order(9)
    @DisplayName("POST /api/accounts/{id}/withdraw — emits MONEY_WITHDRAWN, decreases balance")
    void withdraw_sufficientFunds_decreasesBalance() throws Exception {
        MoneyRequest req = new MoneyRequest(new BigDecimal("100.00"), "Rent");

        mockMvc.perform(post("/api/accounts/" + accountId + "/withdraw")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(650.00))
                .andExpect(jsonPath("$.version").value(4));
    }

    @Test
    @Order(10)
    @DisplayName("POST /api/accounts/{id}/withdraw — insufficient funds returns 422")
    void withdraw_insufficientFunds_returns422() throws Exception {
        MoneyRequest req = new MoneyRequest(new BigDecimal("99999.00"), "Big withdrawal");

        mockMvc.perform(post("/api/accounts/" + accountId + "/withdraw")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnprocessableEntity());
    }

    // ──────────────────────────────────────────────────────────────
    // Event history — full audit trail
    // ──────────────────────────────────────────────────────────────

    @Test
    @Order(11)
    @DisplayName("GET /api/accounts/{id}/events — returns full event history (4 events)")
    void getEventHistory_afterMultipleOperations_returnsFourEvents() throws Exception {
        mockMvc.perform(get("/api/accounts/" + accountId + "/events"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[0].eventType").value("ACCOUNT_OPENED"))
                .andExpect(jsonPath("$[1].eventType").value("MONEY_DEPOSITED"))
                .andExpect(jsonPath("$[2].eventType").value("MONEY_DEPOSITED"))
                .andExpect(jsonPath("$[3].eventType").value("MONEY_WITHDRAWN"))
                .andExpect(jsonPath("$[0].sequenceNo").value(1))
                .andExpect(jsonPath("$[3].sequenceNo").value(4));
    }

    @Test
    @Order(12)
    @DisplayName("GET /api/accounts/{id}/events — events contain correct JSON payload")
    void getEventHistory_firstEvent_hasCorrectPayload() throws Exception {
        mockMvc.perform(get("/api/accounts/" + accountId + "/events"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].payload").value(
                        org.hamcrest.Matchers.containsString("Alice Smith")))
                .andExpect(jsonPath("$[0].payload").value(
                        org.hamcrest.Matchers.containsString("500")));
    }

    // ──────────────────────────────────────────────────────────────
    // Close account
    // ──────────────────────────────────────────────────────────────

    @Test
    @Order(13)
    @DisplayName("POST /api/accounts/{id}/close — emits ACCOUNT_CLOSED, status becomes CLOSED")
    void closeAccount_activeAccount_returnsClosed() throws Exception {
        mockMvc.perform(post("/api/accounts/" + accountId + "/close")
                        .param("reason", "Customer request"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"))
                .andExpect(jsonPath("$.version").value(5));
    }

    @Test
    @Order(14)
    @DisplayName("POST /api/accounts/{id}/deposit — on closed account returns 409")
    void deposit_onClosedAccount_returns409() throws Exception {
        MoneyRequest req = new MoneyRequest(new BigDecimal("100.00"), "Should fail");

        mockMvc.perform(post("/api/accounts/" + accountId + "/deposit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isConflict());
    }

    @Test
    @Order(15)
    @DisplayName("POST /api/accounts/{id}/close — on already-closed account returns 409")
    void closeAccount_alreadyClosed_returns409() throws Exception {
        mockMvc.perform(post("/api/accounts/" + accountId + "/close")
                        .param("reason", "Duplicate close"))
                .andExpect(status().isConflict());
    }

    // ──────────────────────────────────────────────────────────────
    // Final event history — 5 events
    // ──────────────────────────────────────────────────────────────

    @Test
    @Order(16)
    @DisplayName("GET /api/accounts/{id}/events — final history has 5 events including ACCOUNT_CLOSED")
    void getEventHistory_afterClose_hasFiveEvents() throws Exception {
        mockMvc.perform(get("/api/accounts/" + accountId + "/events"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$[4].eventType").value("ACCOUNT_CLOSED"));
    }
}
