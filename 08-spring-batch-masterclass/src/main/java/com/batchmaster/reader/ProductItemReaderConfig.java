package com.batchmaster.reader;

import com.batchmaster.config.BatchProperties;
import com.batchmaster.domain.Product;
import org.springframework.batch.item.file.FlatFileItemReader;
import org.springframework.batch.item.file.builder.FlatFileItemReaderBuilder;
import org.springframework.batch.item.file.mapping.BeanWrapperFieldSetMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import java.io.IOException;

/**
 * Demonstrates FlatFileItemReader (single file) and
 * MultiResourceItemReader (glob pattern across multiple files).
 */
@Configuration
public class ProductItemReaderConfig {

    @Autowired
    private BatchProperties batchProperties;

    /**
     * Reads a single products.csv file using FlatFileItemReader.
     * Demonstrates: BeanWrapperFieldSetMapper, skipping header,
     * configuring column names via DefaultLineMapper.
     */
    @Bean
    public FlatFileItemReader<Product> productCsvItemReader() {
        BeanWrapperFieldSetMapper<Product> fieldSetMapper = new BeanWrapperFieldSetMapper<>();
        fieldSetMapper.setTargetType(Product.class);
        fieldSetMapper.setConversionService(null); // use default conversion

        return new FlatFileItemReaderBuilder<Product>()
                .name("productCsvItemReader")
                .resource(new ClassPathResource("input/products.csv"))
                .linesToSkip(1)                          // skip header
                .delimited()
                .delimiter(",")
                .names("sku", "name", "category", "price", "cost", "stockQuantity",
                        "status", "supplier", "brand", "description", "weightKg")
                .fieldSetMapper(fieldSetMapper)
                .build();
    }

    /**
     * Reads ALL products_*.csv files using MultiResourceItemReader.
     * Demonstrates: delegate reader pattern, sorted resource ordering.
     */
    @Bean
    public org.springframework.batch.item.file.MultiResourceItemReader<Product> multiResourceProductItemReader() throws IOException {
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        Resource[] resources = resolver.getResources("classpath:input/products_part*.csv");

        BeanWrapperFieldSetMapper<Product> fieldSetMapper = new BeanWrapperFieldSetMapper<>();
        fieldSetMapper.setTargetType(Product.class);

        FlatFileItemReader<Product> delegate = new FlatFileItemReaderBuilder<Product>()
                .name("productCsvPartDelegate")
                .linesToSkip(1)
                .delimited()
                .delimiter(",")
                .names("sku", "name", "category", "price", "cost", "stockQuantity",
                        "status", "supplier", "brand", "description", "weightKg")
                .fieldSetMapper(fieldSetMapper)
                .build();

        org.springframework.batch.item.file.MultiResourceItemReader<Product> reader =
                new org.springframework.batch.item.file.MultiResourceItemReader<>();
        reader.setName("multiResourceProductItemReader");
        reader.setResources(resources);
        reader.setDelegate(delegate);
        reader.setSaveState(true);
        return reader;
    }
}
