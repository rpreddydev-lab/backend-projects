package com.elasticsearch.api;

import com.elasticsearch.document.Product;
import com.elasticsearch.dto.ProductRequest;
import com.elasticsearch.dto.SearchResponse;
import com.elasticsearch.service.ProductService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doNothing;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ProductController.class)
class ProductControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper mapper;

    @MockBean ProductService productService;

    // ── Helpers ───────────────────────────────────────────────────────────

    private Product sampleProduct(String id, String name) {
        return new Product(id, name, "desc", "Electronics", 100.0, 10,
                List.of("tag1"), true, LocalDate.now(), 4.5);
    }

    private ProductRequest sampleRequest(String name) {
        return new ProductRequest(name, "desc", "Electronics", 100.0, 10,
                List.of("tag1"), true, LocalDate.now(), 4.5);
    }

    // ── POST /api/products ────────────────────────────────────────────────

    @Test
    void create_returns201() throws Exception {
        Product p = sampleProduct("abc", "New Phone");
        given(productService.save(any())).willReturn(p);

        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(sampleRequest("New Phone"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("New Phone"));
    }

    // ── GET /api/products ─────────────────────────────────────────────────

    @Test
    void findAll_returnsOkWithList() throws Exception {
        given(productService.findAll()).willReturn(List.of(sampleProduct("1", "A")));

        mockMvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("A"));
    }

    // ── GET /api/products/{id} ────────────────────────────────────────────

    @Test
    void findById_found_returns200() throws Exception {
        given(productService.findById("1")).willReturn(Optional.of(sampleProduct("1", "Found")));

        mockMvc.perform(get("/api/products/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Found"));
    }

    @Test
    void findById_notFound_returns404() throws Exception {
        given(productService.findById("99")).willReturn(Optional.empty());

        mockMvc.perform(get("/api/products/99"))
                .andExpect(status().isNotFound());
    }

    // ── PUT /api/products/{id} ────────────────────────────────────────────

    @Test
    void update_returns200() throws Exception {
        Product updated = sampleProduct("1", "Updated");
        given(productService.update(eq("1"), any())).willReturn(updated);

        mockMvc.perform(put("/api/products/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(sampleRequest("Updated"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated"));
    }

    @Test
    void update_notFound_returns404() throws Exception {
        given(productService.update(eq("99"), any()))
                .willThrow(new NoSuchElementException("Product not found: 99"));

        mockMvc.perform(put("/api/products/99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(sampleRequest("X"))))
                .andExpect(status().isNotFound());
    }

    // ── DELETE /api/products/{id} ─────────────────────────────────────────

    @Test
    void deleteProduct_returns204() throws Exception {
        doNothing().when(productService).delete("1");

        mockMvc.perform(delete("/api/products/1"))
                .andExpect(status().isNoContent());
    }

    // ── GET /api/products/category/{category} ─────────────────────────────

    @Test
    void byCategory_returnsList() throws Exception {
        given(productService.findByCategory("Electronics"))
                .willReturn(List.of(sampleProduct("1", "Phone")));

        mockMvc.perform(get("/api/products/category/Electronics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].category").value("Electronics"));
    }

    // ── GET /api/products/price-range ─────────────────────────────────────

    @Test
    void byPriceRange_returnsProducts() throws Exception {
        given(productService.findByPriceRange(50.0, 200.0))
                .willReturn(List.of(sampleProduct("1", "Cheap Phone")));

        mockMvc.perform(get("/api/products/price-range?min=50&max=200"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Cheap Phone"));
    }

    // ── GET /api/products/search ──────────────────────────────────────────

    @Test
    void search_returnsSearchResponse() throws Exception {
        SearchResponse<Product> resp = SearchResponse.of(
                List.of(sampleProduct("1", "iPhone")), 1L, 0, 10, Map.of());
        given(productService.search(eq("iPhone"), eq(0), eq(10))).willReturn(resp);

        mockMvc.perform(get("/api/products/search?q=iPhone"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalHits").value(1))
                .andExpect(jsonPath("$.content[0].name").value("iPhone"));
    }

    // ── GET /api/products/search/advanced ────────────────────────────────

    @Test
    void advancedSearch_returnsSearchResponse() throws Exception {
        SearchResponse<Product> resp = SearchResponse.of(
                List.of(sampleProduct("1", "Galaxy")), 1L, 0, 10, Map.of());
        given(productService.advancedSearch(any(), eq("Electronics"), any(), any(), eq(0), eq(10)))
                .willReturn(resp);

        mockMvc.perform(get("/api/products/search/advanced?category=Electronics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalHits").value(1));
    }

    // ── GET /api/products/aggregations/categories ─────────────────────────

    @Test
    void aggregateByCategory_returnsMap() throws Exception {
        given(productService.aggregateByCategory())
                .willReturn(Map.of("Electronics", 5L, "Audio", 2L));

        mockMvc.perform(get("/api/products/aggregations/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.Electronics").value(5));
    }

    // ── POST /api/products/bulk ───────────────────────────────────────────

    @Test
    void bulkIndex_returns201() throws Exception {
        doNothing().when(productService).bulkIndex(any());

        mockMvc.perform(post("/api/products/bulk")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(List.of(sampleRequest("Bulk1")))))
                .andExpect(status().isCreated());
    }
}
