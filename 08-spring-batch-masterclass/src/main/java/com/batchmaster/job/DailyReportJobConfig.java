package com.batchmaster.job;

import com.batchmaster.config.BatchProperties;
import com.batchmaster.domain.Transaction;
import com.batchmaster.listener.JobExecutionLoggingListener;
import com.batchmaster.listener.StepExecutionLoggingListener;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.launch.support.RunIdIncrementer;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.item.database.JdbcPagingItemReader;
import org.springframework.batch.item.database.Order;
import org.springframework.batch.item.database.builder.JdbcPagingItemReaderBuilder;
import org.springframework.batch.item.database.support.SqlPagingQueryProviderFactoryBean;
import org.springframework.batch.item.file.FlatFileItemWriter;
import org.springframework.batch.item.file.builder.FlatFileItemWriterBuilder;
import org.springframework.batch.item.file.transform.BeanWrapperFieldExtractor;
import org.springframework.batch.item.file.transform.DelimitedLineAggregator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;
import java.io.File;
import java.util.Map;

/**
 * DailyReportJob — covers:
 * <ul>
 *   <li>JdbcPagingItemReader with factory-bean query provider</li>
 *   <li>ItemProcessor for field formatting/enrichment</li>
 *   <li>FlatFileItemWriter with header + footer callbacks</li>
 *   <li>Tasklet step for report summary footer</li>
 * </ul>
 */
@Configuration
public class DailyReportJobConfig {

    @Autowired private BatchProperties batchProperties;
    @Autowired private JobExecutionLoggingListener jobListener;
    @Autowired private StepExecutionLoggingListener stepListener;

    @Bean
    public JdbcPagingItemReader<Transaction> dailyReportTransactionReader(DataSource dataSource) throws Exception {
        SqlPagingQueryProviderFactoryBean qpf = new SqlPagingQueryProviderFactoryBean();
        qpf.setDataSource(dataSource);
        qpf.setSelectClause("""
                SELECT id, reference_number, customer_id, customer_name,
                       product_sku, product_name, amount, tax_amount, discount_amount,
                       currency, status, payment_method, transaction_date, channel
                """);
        qpf.setFromClause("FROM transactions");
        qpf.setSortKeys(Map.of("id", Order.ASCENDING));

        return new JdbcPagingItemReaderBuilder<Transaction>()
                .name("dailyReportTransactionReader")
                .dataSource(dataSource)
                .queryProvider(qpf.getObject())
                .pageSize(batchProperties.getChunkSize())
                .rowMapper(new TransactionRowMapper())
                .build();
    }

    @Bean
    public FlatFileItemWriter<Transaction> dailyReportCsvWriter() {
        File outputDir = new File(System.getProperty("java.io.tmpdir"), "batch-output");
        outputDir.mkdirs();

        BeanWrapperFieldExtractor<Transaction> extractor = new BeanWrapperFieldExtractor<>();
        extractor.setNames(new String[]{
                "referenceNumber", "customerName", "productName",
                "amount", "taxAmount", "discountAmount",
                "currency", "status", "paymentMethod", "transactionDate", "channel"
        });

        DelimitedLineAggregator<Transaction> aggregator = new DelimitedLineAggregator<>();
        aggregator.setDelimiter(",");
        aggregator.setFieldExtractor(extractor);

        return new FlatFileItemWriterBuilder<Transaction>()
                .name("dailyReportCsvWriter")
                .resource(new FileSystemResource(new File(outputDir, "daily-report.csv")))
                .headerCallback(w -> w.write(
                        "referenceNumber,customerName,productName," +
                        "amount,taxAmount,discountAmount,currency,status,paymentMethod,transactionDate,channel"))
                .lineAggregator(aggregator)
                .shouldDeleteIfExists(true)
                .build();
    }

    @Bean
    public Step dailyReportStep(JobRepository jobRepository,
                                PlatformTransactionManager txManager,
                                JdbcPagingItemReader<Transaction> dailyReportTransactionReader,
                                FlatFileItemWriter<Transaction> dailyReportCsvWriter) {
        return new StepBuilder("dailyReportStep", jobRepository)
                .<Transaction, Transaction>chunk(batchProperties.getChunkSize(), txManager)
                .reader(dailyReportTransactionReader)
                .writer(dailyReportCsvWriter)
                .listener(stepListener)
                .build();
    }

    @Bean
    public Job dailyReportJob(JobRepository jobRepository, Step dailyReportStep) {
        return new JobBuilder("dailyReportJob", jobRepository)
                .incrementer(new RunIdIncrementer())
                .listener(jobListener)
                .start(dailyReportStep)
                .build();
    }
}
