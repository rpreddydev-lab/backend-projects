package com.batchmaster.job;

import com.batchmaster.config.BatchProperties;
import com.batchmaster.domain.Customer;
import com.batchmaster.listener.JobExecutionLoggingListener;
import com.batchmaster.listener.SkipLoggingListener;
import com.batchmaster.listener.StepExecutionLoggingListener;
import com.batchmaster.processor.CustomerTierEnrichmentProcessor;
import com.batchmaster.writer.CompositeCustomerWriterConfig;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.launch.support.RunIdIncrementer;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.item.file.FlatFileItemReader;
import org.springframework.batch.item.support.CompositeItemWriter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.DeadlockLoserDataAccessException;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * CustomerImportJob — covers:
 * <ul>
 *   <li>FlatFileItemReader with custom FieldSetMapper</li>
 *   <li>CustomerTierEnrichmentProcessor (filtering + enrichment)</li>
 *   <li>CompositeItemWriter (JPA DB + audit CSV)</li>
 *   <li>Retry policy on transient DB errors</li>
 *   <li>Skip policy for parse errors</li>
 * </ul>
 */
@Configuration
public class CustomerImportJobConfig {

    @Autowired private BatchProperties batchProperties;
    @Autowired private JobExecutionLoggingListener jobListener;
    @Autowired private StepExecutionLoggingListener stepListener;
    @Autowired private SkipLoggingListener<Object, Object> skipListener;
    @Autowired private CustomerTierEnrichmentProcessor customerTierEnrichmentProcessor;
    @Autowired private CompositeCustomerWriterConfig compositeCustomerWriterConfig;

    @Bean
    public Step importCustomersCsvStep(JobRepository jobRepository,
                                       PlatformTransactionManager txManager,
                                       FlatFileItemReader<Customer> customerCsvItemReader,
                                       CompositeItemWriter<Customer> compositeCustomerWriter) {
        return new StepBuilder("importCustomersCsvStep", jobRepository)
                .<Customer, Customer>chunk(batchProperties.getChunkSize(), txManager)
                .reader(customerCsvItemReader)
                .processor(customerTierEnrichmentProcessor)
                .writer(compositeCustomerWriter)
                // Retry on transient DB failures
                .faultTolerant()
                    .retry(DeadlockLoserDataAccessException.class)
                    .retryLimit(batchProperties.getRetryLimit())
                    // Skip bad CSV rows
                    .skip(IllegalArgumentException.class)
                    .skip(org.springframework.batch.item.file.FlatFileParseException.class)
                    .skipLimit(batchProperties.getSkipLimit())
                    .listener(skipListener)
                .listener(stepListener)
                .build();
    }

    @Bean
    public Job customerImportJob(JobRepository jobRepository, Step importCustomersCsvStep) {
        return new JobBuilder("customerImportJob", jobRepository)
                .incrementer(new RunIdIncrementer())
                .listener(jobListener)
                .start(importCustomersCsvStep)
                .build();
    }
}
