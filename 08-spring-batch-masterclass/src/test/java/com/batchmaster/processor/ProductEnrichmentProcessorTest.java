package com.batchmaster.processor;

import com.batchmaster.domain.Product;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class ProductEnrichmentProcessorTest {

    private final ProductEnrichmentProcessor processor = new ProductEnrichmentProcessor();

    @Test
    void process_uppercasesSku() throws Exception {
        Product p = product("prd-001", BigDecimal.valueOf(100), BigDecimal.valueOf(60));
        processor.process(p);
        assertThat(p.getSku()).isEqualTo("PRD-001");
    }

    @Test
    void process_defaultsNullStatusToActive() throws Exception {
        Product p = product("PRD-001", BigDecimal.valueOf(100), BigDecimal.valueOf(60));
        p.setStatus(null);
        processor.process(p);
        assertThat(p.getStatus()).isEqualTo("ACTIVE");
    }

    @Test
    void process_defaultsNegativeStockToZero() throws Exception {
        Product p = product("PRD-001", BigDecimal.valueOf(100), BigDecimal.valueOf(60));
        p.setStockQuantity(-5);
        processor.process(p);
        assertThat(p.getStockQuantity()).isZero();
    }

    @Test
    void process_appendsMarginToDescription() throws Exception {
        Product p = product("PRD-001", BigDecimal.valueOf(100), BigDecimal.valueOf(60));
        p.setDescription("A product");
        processor.process(p);
        assertThat(p.getDescription()).contains("[Margin: 40.00%]");
    }

    @Test
    void process_zeroCost_noMarginAppended() throws Exception {
        Product p = product("PRD-001", BigDecimal.valueOf(100), BigDecimal.ZERO);
        p.setDescription("A product");
        processor.process(p);
        assertThat(p.getDescription()).doesNotContain("Margin");
    }

    private Product product(String sku, BigDecimal price, BigDecimal cost) {
        Product p = new Product();
        p.setSku(sku);
        p.setName("Test");
        p.setStatus("ACTIVE");
        p.setPrice(price);
        p.setCost(cost);
        p.setStockQuantity(10);
        return p;
    }
}
