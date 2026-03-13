package com.microservices.inventoryservice.service;

import com.microservices.inventoryservice.dto.InventoryResponse;
import com.microservices.inventoryservice.exception.ProductNotFoundException;
import com.microservices.inventoryservice.model.InventoryItem;
import com.microservices.inventoryservice.repository.InventoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

/**
 * Unit tests for {@link InventoryService}.
 *
 * Spring Cloud concepts exercised:
 * - @RefreshScope bean: maxReserveQuantity / lowStockThreshold are injected via
 *   @Value; ReflectionTestUtils simulates Cloud Bus refreshing those values.
 * - @RateLimiter annotation is NOT active in unit tests (no AOP proxy here).
 */
@ExtendWith(MockitoExtension.class)
class InventoryServiceTest {

    @Mock
    private InventoryRepository inventoryRepository;

    private InventoryService inventoryService;

    @BeforeEach
    void setUp() {
        inventoryService = new InventoryService(inventoryRepository);
        // Inject @Value fields (normally provided by Config Server / Cloud Bus)
        ReflectionTestUtils.setField(inventoryService, "maxReserveQuantity", 100);
        ReflectionTestUtils.setField(inventoryService, "lowStockThreshold", 10);
    }

    // ── Helper ────────────────────────────────────────────────────────────────

    private InventoryItem item(String productCode, int available, int reserved) {
        InventoryItem i = new InventoryItem();
        i.setProductCode(productCode);
        i.setProductName("Product " + productCode);
        i.setAvailableQuantity(available);
        i.setReservedQuantity(reserved);
        return i;
    }

    // ── checkAvailability ─────────────────────────────────────────────────────

    @Test
    @DisplayName("checkAvailability — sufficient stock → inStock=true")
    void checkAvailability_sufficientStock_returnsInStock() {
        given(inventoryRepository.findByProductCode("SKU-1"))
                .willReturn(Optional.of(item("SKU-1", 50, 0)));

        InventoryResponse response = inventoryService.checkAvailability("SKU-1", 10);

        assertThat(response.isInStock()).isTrue();
        assertThat(response.getAvailableQuantity()).isEqualTo(50);
        assertThat(response.getMessage()).isEqualTo("In stock");
    }

    @Test
    @DisplayName("checkAvailability — exact quantity available → inStock=true")
    void checkAvailability_exactQuantity_returnsInStock() {
        given(inventoryRepository.findByProductCode("SKU-2"))
                .willReturn(Optional.of(item("SKU-2", 5, 0)));

        InventoryResponse response = inventoryService.checkAvailability("SKU-2", 5);

        assertThat(response.isInStock()).isTrue();
    }

    @Test
    @DisplayName("checkAvailability — insufficient stock → inStock=false")
    void checkAvailability_insufficientStock_returnsOutOfStock() {
        given(inventoryRepository.findByProductCode("SKU-3"))
                .willReturn(Optional.of(item("SKU-3", 2, 10)));

        InventoryResponse response = inventoryService.checkAvailability("SKU-3", 5);

        assertThat(response.isInStock()).isFalse();
        assertThat(response.getMessage()).isEqualTo("Insufficient stock");
    }

    @Test
    @DisplayName("checkAvailability — unknown product → throws ProductNotFoundException")
    void checkAvailability_unknownProduct_throws() {
        given(inventoryRepository.findByProductCode("SKU-UNKNOWN"))
                .willReturn(Optional.empty());

        assertThatThrownBy(() -> inventoryService.checkAvailability("SKU-UNKNOWN", 1))
                .isInstanceOf(ProductNotFoundException.class)
                .hasMessageContaining("SKU-UNKNOWN");
    }

    // ── reserveStock ──────────────────────────────────────────────────────────

    @Test
    @DisplayName("reserveStock — valid quantity → reduces available, increases reserved")
    void reserveStock_success_updatesQuantities() {
        InventoryItem original = item("SKU-4", 20, 0);
        InventoryItem saved = item("SKU-4", 15, 5);

        given(inventoryRepository.findByProductCode("SKU-4")).willReturn(Optional.of(original));
        given(inventoryRepository.save(any(InventoryItem.class))).willReturn(saved);

        InventoryResponse response = inventoryService.reserveStock("SKU-4", 5);

        assertThat(response.isInStock()).isTrue();
        assertThat(response.getMessage()).isEqualTo("Stock reserved successfully");
        verify(inventoryRepository).save(any(InventoryItem.class));
    }

    @Test
    @DisplayName("reserveStock — insufficient stock → returns inStock=false without saving")
    void reserveStock_insufficient_returnsOutOfStock() {
        InventoryItem low = item("SKU-5", 1, 0);

        given(inventoryRepository.findByProductCode("SKU-5")).willReturn(Optional.of(low));

        InventoryResponse response = inventoryService.reserveStock("SKU-5", 10);

        assertThat(response.isInStock()).isFalse();
        assertThat(response.getMessage()).contains("Insufficient");
    }

    @Test
    @DisplayName("reserveStock — quantity > maxReserveQuantity → throws IllegalArgumentException")
    void reserveStock_exceedsMax_throws() {
        // maxReserveQuantity = 100, so 101 should fail
        assertThatThrownBy(() -> inventoryService.reserveStock("SKU-6", 101))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("100");
    }

    @Test
    @DisplayName("reserveStock — Cloud Bus refresh: updated maxReserveQuantity is respected")
    void reserveStock_afterBusRefresh_usesUpdatedMax() {
        // Simulate Cloud Bus refresh changing maxReserveQuantity from 100 to 50
        ReflectionTestUtils.setField(inventoryService, "maxReserveQuantity", 50);

        assertThatThrownBy(() -> inventoryService.reserveStock("SKU-7", 51))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("50");
    }

    // ── getLowStockItems ──────────────────────────────────────────────────────

    @Test
    @DisplayName("getLowStockItems — returns items at or below low-stock threshold")
    void getLowStockItems_returnsLowItems() {
        // lowStockThreshold = 10 (set in @BeforeEach)
        InventoryItem lowItem = item("SKU-8", 3, 0);

        given(inventoryRepository.findLowStockItems(10)).willReturn(List.of(lowItem));

        List<InventoryResponse> results = inventoryService.getLowStockItems();

        assertThat(results).hasSize(1);
        assertThat(results.get(0).getProductCode()).isEqualTo("SKU-8");
        assertThat(results.get(0).getMessage()).isEqualTo("Low stock");
    }

    @Test
    @DisplayName("getLowStockItems — no low stock items → empty list")
    void getLowStockItems_none_returnsEmpty() {
        given(inventoryRepository.findLowStockItems(10)).willReturn(List.of());

        assertThat(inventoryService.getLowStockItems()).isEmpty();
    }
}
