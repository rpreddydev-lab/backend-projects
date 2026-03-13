package com.batchmaster.writer;

import com.batchmaster.domain.Customer;
import org.springframework.batch.item.support.CompositeItemWriter;
import org.springframework.batch.item.database.JpaItemWriter;
import org.springframework.batch.item.file.FlatFileItemWriter;
import org.springframework.batch.item.file.builder.FlatFileItemWriterBuilder;
import org.springframework.batch.item.file.transform.BeanWrapperFieldExtractor;
import org.springframework.batch.item.file.transform.DelimitedLineAggregator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.FileSystemResource;

import java.io.File;
import java.util.List;

/**
 * CompositeItemWriter example: writes each Customer to BOTH
 * the database (JPA) and an audit CSV file simultaneously.
 *
 * Demonstrates: fan-out write pattern via CompositeItemWriter.
 */
@Configuration
public class CompositeCustomerWriterConfig {

    @Bean
    public FlatFileItemWriter<Customer> customerAuditCsvWriter() {
        File outputDir = new File(System.getProperty("java.io.tmpdir"), "batch-output");
        outputDir.mkdirs();

        BeanWrapperFieldExtractor<Customer> extractor = new BeanWrapperFieldExtractor<>();
        extractor.setNames(new String[]{"id", "firstName", "lastName", "email", "tier", "status"});

        DelimitedLineAggregator<Customer> aggregator = new DelimitedLineAggregator<>();
        aggregator.setDelimiter(",");
        aggregator.setFieldExtractor(extractor);

        return new FlatFileItemWriterBuilder<Customer>()
                .name("customerAuditCsvWriter")
                .resource(new FileSystemResource(new File(outputDir, "customers-audit.csv")))
                .headerCallback(w -> w.write("id,firstName,lastName,email,tier,status"))
                .lineAggregator(aggregator)
                .shouldDeleteIfExists(true)
                .build();
    }

    /**
     * Writes to DB (JPA) + audit file in the same chunk.
     * Both writers get the same list of items.
     */
    @Bean
    public CompositeItemWriter<Customer> compositeCustomerWriter(
            JpaItemWriter<Customer> customerJpaItemWriter,
            FlatFileItemWriter<Customer> customerAuditCsvWriter) throws Exception {

        CompositeItemWriter<Customer> writer = new CompositeItemWriter<>();
        writer.setDelegates(List.of(customerJpaItemWriter, customerAuditCsvWriter));
        writer.afterPropertiesSet();
        return writer;
    }
}
