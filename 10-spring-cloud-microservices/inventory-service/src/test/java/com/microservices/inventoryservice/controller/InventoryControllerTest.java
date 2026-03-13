package com.microservices.inventoryservice.controller;

import com.microservices.inventoryservice.dto.InventoryResponse;
import com.microservices.inventoryservice.exception.ProductNotFoundException;
import com.microservices.inventoryservice.service.InventoryService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Web-layer slice tests for {@link InventoryController}.
 *
 * Spring Cloud concepts exercised:
 * - Config Server + Eureka + Bus are disabled; only the web layer loads.
 * - @RefreshScope on InventoryService is transparent here (MockBean replaces it).
 * - RateLimiter annotation is not active at the controller layer.
 */
@WebMvcTest(InventoryController.class)
@TestPropertySource(properties = {
    "spring.config.import=",
    "spring.cloud.config.enabled=false",
    "eureka.client.enabled=false",
    "spring.cloud.discovery.enabled=false",
    "spring.cloud.bus.enabled=false",
    "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.kafka.KafkaAutoConfiguration"
})
class InventoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private InventoryService inventoryService;

    // ── Helper ────────────────────────────────────────────────────────────────

    private InventoryResponse inStockResponse(String productCode, int available) {
        InventoryResponse r = new InventoryResponse();
        r.setProductCode(productCode);
        r.setProductName("Product " + productCode);
        r.setAvailableQuantity(available);
        r.setInStock(true);
        r.setMessage("In stock");
        return r;
    }

    // ── checkAvailability ─────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /inventory/{code}/check — in stock → 200 with inStock=true")
    void checkAvailability_inStock_returns200() throws Exception {
        given(inventoryService.checkAvailability("SKU-1", 5))
                .willReturn(inStockResponse("SKU-1", 50));

        mockMvc.perform(get("/inventory/SKU-1/check")
                        .param("quantity", "5")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productCode").value("SKU-1"))
                .andExpect(jsonPath("$.inStock").value(true))
                .andExpect(jsonPath("$.availableQuantity").value(50));
    }

    @Test
    @DisplayName("GET /inventory/{code}/check — product not found → 404")
    void checkAvailability_notFound_returns404() throws Exception {
        given(inventoryService.checkAvailability("SKU-MISSING", 1))
                .willThrow(new ProductNotFoundException("Product not found: SKU-MISSING"));

        mockMvc.perform(get("/inventory/SKU-MISSING/check")
                        .param("quantity", "1"))
                .andExpect(status().isNotFound());
    }

    // ── reserveStock ──────────────────────────────────────────────────────────

    @Test
    @DisplayName("PUT /inventory/{code}/reserve — success → 200 with reserved response")
    void reserveStock_success_returns200() throws Exception {
        InventoryResponse reserved = inStockResponse("SKU-2", 45);
        reserved.setMessage("Stock reserved successfully");

        given(inventoryService.reserveStock("SKU-2", 5)).willReturn(reserved);

        mockMvc.perform(put("/inventory/SKU-2/reserve")
                        .param("quantity", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Stock reserved successfully"));
    }

    // ── getLowStockItems ──────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /inventory/low-stock — returns list of low-stock items")
    void getLowStockItems_returnsList() throws Exception {
        InventoryResponse lowItem = new InventoryResponse();
        lowItem.setProductCode("SKU-3");
        lowItem.setProductName("Scarce Widget");
        lowItem.setAvailableQuantity(2);
        lowItem.setInStock(true);
        lowItem.setMessage("Low stock");

        given(inventoryService.getLowStockItems()).willReturn(List.of(lowItem));

        mockMvc.perform(get("/inventory/low-stock"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].productCode").value("SKU-3"))
                .andExpect(jsonPath("$[0].availableQuantity").value(2));
    }

    @Test
    @DisplayName("GET /inventory/low-stock — no low-stock items → empty array")
    void getLowStockItems_empty_returns200WithEmptyArray() throws Exception {
        given(inventoryService.getLowStockItems()).willReturn(List.of());

        mockMvc.perform(get("/inventory/low-stock"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }
}
