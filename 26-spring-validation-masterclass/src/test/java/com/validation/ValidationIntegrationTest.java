package com.validation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.validation.dto.OrderRequest;
import com.validation.dto.RegistrationRequest;
import com.validation.model.Address;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * MockMvc integration tests for validation behaviour.
 *
 * Tests:
 * 1. Valid registration → 201 Created
 * 2. Missing required fields → 400 with violation list
 * 3. Invalid email format → 400
 * 4. Password mismatch (cross-field) → 400
 * 5. Weak password → 400
 * 6. Valid order with valid dates → 200
 * 7. Order with endDate before startDate (cross-field) → 400
 * 8. Order with empty items list → 400
 * 9. Order item with negative quantity → 400
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
class ValidationIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;

    // ─── /api/users/register ─────────────────────────────────────────────────

    @Test
    void register_validRequest_returns201() throws Exception {
        RegistrationRequest req = validRegistration("newuser@example.com");

        mockMvc.perform(post("/api/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("newuser@example.com"));
    }

    @Test
    void register_blankFirstName_returns400WithViolation() throws Exception {
        RegistrationRequest req = validRegistration("blank.fn@example.com");
        req.setFirstName("");

        ResultActions result = mockMvc.perform(post("/api/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());

        result.andExpect(jsonPath("$.violations[*].field", hasItem("firstName")));
    }

    @Test
    void register_invalidEmail_returns400() throws Exception {
        RegistrationRequest req = validRegistration("not-valid");
        req.setEmail("not-valid");

        mockMvc.perform(post("/api/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.violations[*].field", hasItem("email")));
    }

    @Test
    void register_passwordMismatch_returns400() throws Exception {
        RegistrationRequest req = validRegistration("mismatch@example.com");
        req.setConfirmPassword("DifferentP@ss1");

        mockMvc.perform(post("/api/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.violations[*].field", hasItem("confirmPassword")));
    }

    @Test
    void register_weakPassword_returns400() throws Exception {
        RegistrationRequest req = validRegistration("weakpass@example.com");
        req.setPassword("password");
        req.setConfirmPassword("password");

        mockMvc.perform(post("/api/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.violations[*].field", hasItem("password")));
    }

    @Test
    void register_invalidZipCode_returns400() throws Exception {
        RegistrationRequest req = validRegistration("badzip@example.com");
        req.getAddress().setZipCode("ABCDE");

        mockMvc.perform(post("/api/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.violations[*].field", hasItem("address.zipCode")));
    }

    @Test
    void register_duplicateEmail_returns400() throws Exception {
        // First registration succeeds
        RegistrationRequest first = validRegistration("duplicate@example.com");
        mockMvc.perform(post("/api/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(first)))
                .andExpect(status().isCreated());

        // Second with same email fails @UniqueEmail
        RegistrationRequest second = validRegistration("duplicate@example.com");
        mockMvc.perform(post("/api/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(second)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.violations[*].field", hasItem("email")));
    }

    // ─── /api/orders ──────────────────────────────────────────────────────────

    @Test
    void order_validRequest_returns200() throws Exception {
        OrderRequest req = validOrder();

        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerName").value("Alice Smith"))
                .andExpect(jsonPath("$.itemCount").value(2));
    }

    @Test
    void order_deliveryBeforeStart_returns400() throws Exception {
        OrderRequest req = validOrder();
        req.setDeliveryDate(LocalDate.now().plusDays(1)); // start is +2, delivery +1 → invalid
        req.setStartDate(LocalDate.now().plusDays(2));

        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.violations[*].field", hasItem("deliveryDate")));
    }

    @Test
    void order_emptyItems_returns400() throws Exception {
        OrderRequest req = validOrder();
        req.setItems(List.of());

        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.violations[*].field", hasItem("items")));
    }

    @Test
    void order_invalidItemQuantity_returns400() throws Exception {
        OrderRequest req = validOrder();
        req.getItems().get(0).setQuantity(0); // must be >= 1

        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.violations[*].field", hasItem("items[0].quantity")));
    }

    // ─── Factory helpers ──────────────────────────────────────────────────────

    private RegistrationRequest validRegistration(String email) {
        RegistrationRequest req = new RegistrationRequest();
        req.setFirstName("John");
        req.setLastName("Doe");
        req.setEmail(email);
        req.setPassword("SecureP@ss1");
        req.setConfirmPassword("SecureP@ss1");
        req.setPhone("+1-555-123-4567");
        req.setDateOfBirth(LocalDate.of(1990, 5, 15));
        req.setAge(34);
        req.setAddress(new Address("123 Main St", "Springfield", "IL", "62701", "US"));
        return req;
    }

    private OrderRequest validOrder() {
        OrderRequest req = new OrderRequest();
        req.setCustomerName("Alice Smith");
        req.setCustomerEmail("alice@example.com");
        req.setStartDate(LocalDate.now().plusDays(1));
        req.setDeliveryDate(LocalDate.now().plusDays(5));

        OrderRequest.OrderItem item1 = new OrderRequest.OrderItem();
        item1.setProductName("Laptop");
        item1.setQuantity(2);
        item1.setUnitPrice(new BigDecimal("999.99"));

        OrderRequest.OrderItem item2 = new OrderRequest.OrderItem();
        item2.setProductName("Mouse");
        item2.setQuantity(1);
        item2.setUnitPrice(new BigDecimal("29.99"));

        req.setItems(List.of(item1, item2));
        req.setDiscountPercent(new BigDecimal("10.00"));
        return req;
    }
}
