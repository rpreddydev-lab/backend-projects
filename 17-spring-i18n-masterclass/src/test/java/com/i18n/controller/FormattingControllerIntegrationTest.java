package com.i18n.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration tests for {@link FormattingController}.
 */
@SpringBootTest
@AutoConfigureMockMvc
class FormattingControllerIntegrationTest {

    @Autowired MockMvc mockMvc;

    @Test
    @DisplayName("GET /api/formatting?lang=en returns non-blank values and rtl=false")
    void formatEnglish() throws Exception {
        mockMvc.perform(get("/api/formatting")
                        .param("lang", "en")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rtl").value(false))
                .andExpect(jsonPath("$.data.currency").isNotEmpty())
                .andExpect(jsonPath("$.data.number").isNotEmpty())
                .andExpect(jsonPath("$.data.date").isNotEmpty())
                .andExpect(jsonPath("$.data.percent").isNotEmpty());
    }

    @Test
    @DisplayName("GET /api/formatting?lang=ar returns rtl=true")
    void formatArabicRtl() throws Exception {
        mockMvc.perform(get("/api/formatting")
                        .param("lang", "ar")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rtl").value(true));
    }

    @Test
    @DisplayName("GET /api/formatting?lang=de returns locale=de")
    void formatGerman() throws Exception {
        mockMvc.perform(get("/api/formatting")
                        .param("lang", "de")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.locale").value("de"));
    }
}
