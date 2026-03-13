package com.batchmaster.job;

import com.batchmaster.config.BatchProperties;
import com.batchmaster.domain.Product;
import com.batchmaster.listener.JobExecutionLoggingListener;
import com.batchmaster.listener.SkipLoggingListener;
import com.batchmaster.listener.StepExecutionLoggingListener;
import com.batchmaster.processor.CompositeProductProcessorConfig;
import com.batchmaster.reader.ProductItemReaderConfig;
import com.batchmaster.writer.JpaItemWriterConfig;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.launch.support.RunIdIncrementer;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.item.file.FlatFileItemReader;
import org.springframework.batch.item.file.MultiResourceItemReader;
import org.springframework.batch.item.database.JpaItemWriter;
import org.springframework.batch.item.support.CompositeItemProcessor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

import java.io.IOException;

/**
 * ProductImportJob — covers:
 * <ul>
 *   <li>FlatFileItemReader (single CSV)</li>
 *   <li>MultiResourceItemReader (glob pattern)</li>
 *   <li>CompositeItemProcessor (validate + enrich)</li>
 *   <li>JpaItemWriter</li>
 *   <li>Skip policy with SkipListener</li>
 *   <li>RunIdIncrementer for repeatable runs</li>
 * </ul>
 *
 * Two steps:
 *   Step 1: importProductsFromCsv  — reads products.csv
 *   Step 2: importProductsFromMulti — reads products_part*.csv
 */
@Configuration
public class ProductImportJobConfig {

    @Autowired private BatchProperties batchProperties;
    @Autowired private JobExecutionLoggingListener jobListener;
    @Autowired private StepExecutionLoggingListener stepListener;
    @Autowired private SkipLoggingListener<Object, Object> skipListener;

    @Autowired private ProductItemReaderConfig readerConfig;
    @Autowired private CompositeProductProcessorConfig processorConfig;
    @Autowired private JpaItemWriterConfig writerConfig;

    // ── Step 1: single CSV ────────────────────────────────────────────────────

    @Bean
    public Step importProductsCsvStep(JobRepository jobRepository,
                                      PlatformTransactionManager txManager,
                                      FlatFileItemReader<Product> productCsvItemReader,
                                      CompositeItemProcessor<Product, Product> compositeProductProcessor,
                                      JpaItemWriter<Product> productJpaItemWriter) {
        return new StepBuilder("importProductsCsvStep", jobRepository)
                .<Product, Product>chunk(batchProperties.getChunkSize(), txManager)
                .reader(productCsvItemReader)
                .processor(compositeProductProcessor)
                .writer(productJpaItemWriter)
                // skip bad rows up to skipLimit; don't abort the whole job
                .faultTolerant()
                    .skip(IllegalArgumentException.class)
                    .skip(org.springframework.batch.item.file.FlatFileParseException.class)
                    .skipLimit(batchProperties.getSkipLimit())
                    .listener(skipListener)
                .listener(stepListener)
                .build();
    }

    // ── Step 2: multi-resource CSV ────────────────────────────────────────────

    @Bean
    public Step importProductsMultiStep(JobRepository jobRepository,
                                        PlatformTransactionManager txManager,
                                        JpaItemWriter<Product> productJpaItemWriter) throws IOException {
        MultiResourceItemReader<Product> multiReader = readerConfig.multiResourceProductItemReader();
        CompositeItemProcessor<Product, Product> processor;
        try {
            processor = processorConfig.compositeProductProcessor();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

        return new StepBuilder("importProductsMultiStep", jobRepository)
                .<Product, Product>chunk(batchProperties.getChunkSize(), txManager)
                .reader(multiReader)
                .processor(processor)
                .writer(productJpaItemWriter)
                .faultTolerant()
                    .skip(IllegalArgumentException.class)
                    .skipLimit(batchProperties.getSkipLimit())
                    .listener(skipListener)
                .listener(stepListener)
                .build();
    }

    // ── Job ───────────────────────────────────────────────────────────────────

    @Bean
    public Job productImportJob(JobRepository jobRepository,
                                Step importProductsCsvStep,
                                Step importProductsMultiStep) {
        return new JobBuilder("productImportJob", jobRepository)
                .incrementer(new RunIdIncrementer())
                .listener(jobListener)
                .start(importProductsCsvStep)
                .next(importProductsMultiStep)
                .build();
    }
}
