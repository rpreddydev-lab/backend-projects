package com.i18n.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration tests for {@link ProductController}.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ProductControllerIntegrationTest {

    @Autowired MockMvc       mockMvc;
    @Autowired ObjectMapper  objectMapper;

    // ── List ──────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /api/products returns seeded products")
    void listProducts() throws Exception {
        mockMvc.perform(get("/api/products")
                        .header("Accept-Language", "en")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").isArray());
    }

    // ── Pluralization ─────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /api/products/count?n=0&lang=en → 'no items'")
    void countZeroEnglish() throws Exception {
        mockMvc.perform(get("/api/products/count").param("n", "0").param("lang", "en"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.label").value("no items"));
    }

    @Test
    @DisplayName("GET /api/products/count?n=1&lang=en → '1 item'")
    void countOneEnglish() throws Exception {
        mockMvc.perform(get("/api/products/count").param("n", "1").param("lang", "en"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.label").value("1 item"));
    }

    @Test
    @DisplayName("GET /api/products/count?n=7&lang=en → '7 items'")
    void countManyEnglish() throws Exception {
        mockMvc.perform(get("/api/products/count").param("n", "7").param("lang", "en"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.label").value("7 items"));
    }

    @Test
    @DisplayName("GET /api/products/count?n=1&lang=fr → French singular")
    void countOneFrench() throws Exception {
        mockMvc.perform(get("/api/products/count").param("n", "1").param("lang", "fr"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.label").value("1 article"));
    }

    // ── Validation errors ─────────────────────────────────────────────────────

    @Test
    @DisplayName("POST /api/products with invalid body returns validation error in English")
    void createInvalidEnglish() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "name",        "",           // blank – should fail
                "price",       "-5",         // negative – should fail
                "category",    "Electronics",
                "quantity",    "1"
        ));
        mockMvc.perform(post("/api/products")
                        .param("lang", "en")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("POST /api/products with invalid body returns validation error in French")
    void createInvalidFrench() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "name",     "",
                "price",    "-1",
                "category", "Books",
                "quantity", "1"
        ));
        mockMvc.perform(post("/api/products")
                        .param("lang", "fr")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.locale").value("fr"));
    }
}
