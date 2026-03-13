package com.batchmaster.writer;

import com.batchmaster.domain.Transaction;
import org.springframework.batch.item.file.FlatFileItemWriter;
import org.springframework.batch.item.file.builder.FlatFileItemWriterBuilder;
import org.springframework.batch.item.file.transform.BeanWrapperFieldExtractor;
import org.springframework.batch.item.file.transform.DelimitedLineAggregator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.FileSystemResource;

import java.io.File;
import java.io.IOException;

/**
 * FlatFileItemWriter for writing Transaction data to a CSV report.
 * Demonstrates: BeanWrapperFieldExtractor, DelimitedLineAggregator, header callback.
 */
@Configuration
public class TransactionCsvItemWriterConfig {

    @Bean
    public FlatFileItemWriter<Transaction> transactionReportCsvWriter() throws IOException {
        // Ensure output directory exists
        File outputDir = new File(System.getProperty("java.io.tmpdir"), "batch-output");
        outputDir.mkdirs();

        // Fields to extract from Transaction bean
        BeanWrapperFieldExtractor<Transaction> fieldExtractor = new BeanWrapperFieldExtractor<>();
        fieldExtractor.setNames(new String[]{
                "referenceNumber", "customerId", "customerName",
                "productSku", "productName", "amount",
                "taxAmount", "discountAmount", "currency",
                "status", "paymentMethod", "transactionDate", "channel"
        });

        DelimitedLineAggregator<Transaction> lineAggregator = new DelimitedLineAggregator<>();
        lineAggregator.setDelimiter(",");
        lineAggregator.setFieldExtractor(fieldExtractor);

        return new FlatFileItemWriterBuilder<Transaction>()
                .name("transactionReportCsvWriter")
                .resource(new FileSystemResource(new File(outputDir, "transactions-report.csv")))
                .headerCallback(writer -> writer.write(
                        "referenceNumber,customerId,customerName,productSku,productName," +
                        "amount,taxAmount,discountAmount,currency,status,paymentMethod,transactionDate,channel"))
                .lineAggregator(lineAggregator)
                .shouldDeleteIfExists(true)   // overwrite each run
                .build();
    }
}
