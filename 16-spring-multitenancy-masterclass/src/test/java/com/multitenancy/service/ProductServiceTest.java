package com.multitenancy.service;

import com.multitenancy.context.TenantContext;
import com.multitenancy.entity.Product;
import com.multitenancy.repository.ProductRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private ProductService productService;

    @BeforeEach
    void setTenant() {
        TenantContext.setTenantId("acme");
    }

    @AfterEach
    void clearTenant() {
        TenantContext.clear();
    }

    @Test
    void findAll_returnsOnlyCurrentTenantProducts() {
        Product p1 = buildProduct(1L, "Widget", "acme");
        when(productRepository.findByTenantId("acme")).thenReturn(List.of(p1));

        List<Product> result = productService.findAll();
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getTenantId()).isEqualTo("acme");
    }

    @Test
    void findById_found_returnsProduct() {
        Product p = buildProduct(1L, "Widget", "acme");
        when(productRepository.findByIdAndTenantId(1L, "acme")).thenReturn(Optional.of(p));

        assertThat(productService.findById(1L).getName()).isEqualTo("Widget");
    }

    @Test
    void findById_notFound_throwsNoSuchElement() {
        when(productRepository.findByIdAndTenantId(99L, "acme")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> productService.findById(99L))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("acme");
    }

    @Test
    void create_setsTenantId() {
        Product saved = buildProduct(1L, "Gadget", "acme");
        when(productRepository.save(any())).thenReturn(saved);

        Product result = productService.create("Gadget", null, 9.99, 10);
        verify(productRepository).save(argThat(p -> "acme".equals(p.getTenantId())));
    }

    @Test
    void delete_productExists_deletesIt() {
        when(productRepository.existsByIdAndTenantId(1L, "acme")).thenReturn(true);

        productService.delete(1L);
        verify(productRepository).deleteByIdAndTenantId(1L, "acme");
    }

    @Test
    void delete_notFound_throwsException() {
        when(productRepository.existsByIdAndTenantId(99L, "acme")).thenReturn(false);
        assertThatThrownBy(() -> productService.delete(99L))
                .isInstanceOf(NoSuchElementException.class);
    }

    @Test
    void count_returnsCountForTenant() {
        when(productRepository.countByTenantId("acme")).thenReturn(5L);
        assertThat(productService.count()).isEqualTo(5L);
    }

    @Test
    void noTenant_throwsIllegalState() {
        TenantContext.clear();
        assertThatThrownBy(() -> productService.findAll())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("No tenant");
    }

    private Product buildProduct(Long id, String name, String tenantId) {
        Product p = new Product(name, null, 10.0, 5);
        p.setTenantId(tenantId);
        return p;
    }
}
