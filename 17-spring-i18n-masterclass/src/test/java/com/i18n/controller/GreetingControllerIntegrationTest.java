package com.i18n.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration tests for {@link GreetingController} – verifies locale-aware
 * responses for all five supported locales.
 */
@SpringBootTest
@AutoConfigureMockMvc
class GreetingControllerIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;

    // ── /api/greeting ─────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /api/greeting returns 'Hello' for Accept-Language: en")
    void helloEnglish() throws Exception {
        mockMvc.perform(get("/api/greeting")
                        .header("Accept-Language", "en")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.locale").value("en"))
                .andExpect(jsonPath("$.data.message").value("Hello"));
    }

    @Test
    @DisplayName("GET /api/greeting?lang=fr returns 'Bonjour'")
    void helloFrench() throws Exception {
        mockMvc.perform(get("/api/greeting")
                        .param("lang", "fr")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.message").value("Bonjour"))
                .andExpect(jsonPath("$.locale").value("fr"));
    }

    @Test
    @DisplayName("GET /api/greeting?lang=de returns 'Hallo'")
    void helloGerman() throws Exception {
        mockMvc.perform(get("/api/greeting")
                        .param("lang", "de")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.message").value("Hallo"));
    }

    @Test
    @DisplayName("GET /api/greeting?lang=es returns 'Hola'")
    void helloSpanish() throws Exception {
        mockMvc.perform(get("/api/greeting")
                        .param("lang", "es")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.message").value("Hola"));
    }

    @Test
    @DisplayName("GET /api/greeting?lang=ar returns non-empty Arabic greeting")
    void helloArabic() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/greeting")
                        .param("lang", "ar")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        String message = root.path("data").path("message").asText();
        assertThat(message).isNotBlank().isNotEqualTo("Hello");
    }

    // ── /api/greeting/welcome ─────────────────────────────────────────────────

    @Test
    @DisplayName("GET /api/greeting/welcome?name=Alice&lang=fr includes 'Alice' in French greeting")
    void welcomeFrench() throws Exception {
        mockMvc.perform(get("/api/greeting/welcome")
                        .param("name", "Alice")
                        .param("lang", "fr")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.message").value("Bienvenue, Alice\u00a0!"));
    }

    // ── /api/greeting/all ─────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /api/greeting/all?lang=en returns all greeting keys")
    void allGreetingsEnglish() throws Exception {
        mockMvc.perform(get("/api/greeting/all")
                        .param("lang", "en")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hello").value("Hello"))
                .andExpect(jsonPath("$.data.welcome").value("Welcome, Alice!"))
                .andExpect(jsonPath("$.data.morning").value("Good morning, Alice!"))
                .andExpect(jsonPath("$.data.afternoon").value("Good afternoon, Alice!"))
                .andExpect(jsonPath("$.data.evening").value("Good evening, Alice!"));
    }
}
