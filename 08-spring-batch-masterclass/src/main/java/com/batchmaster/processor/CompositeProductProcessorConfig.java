package com.batchmaster.processor;

import com.batchmaster.domain.Product;
import org.springframework.batch.item.support.CompositeItemProcessor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Demonstrates {@link CompositeItemProcessor}: chains multiple processors
 * so output of one becomes input to the next.
 *
 * Chain: ProductValidatingProcessor → ProductEnrichmentProcessor
 */
@Configuration
public class CompositeProductProcessorConfig {

    @Autowired
    private ProductValidatingProcessor productValidatingProcessor;

    @Autowired
    private ProductEnrichmentProcessor productEnrichmentProcessor;

    @Bean
    public CompositeItemProcessor<Product, Product> compositeProductProcessor() throws Exception {
        CompositeItemProcessor<Product, Product> processor = new CompositeItemProcessor<>();
        processor.setDelegates(List.of(productValidatingProcessor, productEnrichmentProcessor));
        processor.afterPropertiesSet();
        return processor;
    }
}
