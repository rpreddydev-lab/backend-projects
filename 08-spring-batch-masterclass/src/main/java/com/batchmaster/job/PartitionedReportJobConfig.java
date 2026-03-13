package com.batchmaster.job;

import com.batchmaster.config.BatchProperties;
import com.batchmaster.domain.Transaction;
import com.batchmaster.listener.JobExecutionLoggingListener;
import com.batchmaster.listener.StepExecutionLoggingListener;
import com.batchmaster.repository.TransactionRepository;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.launch.support.RunIdIncrementer;
import org.springframework.batch.core.partition.support.Partitioner;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.item.ExecutionContext;
import org.springframework.batch.item.database.JpaPagingItemReader;
import org.springframework.batch.item.database.builder.JpaPagingItemReaderBuilder;
import org.springframework.batch.item.file.FlatFileItemWriter;
import org.springframework.batch.item.file.builder.FlatFileItemWriterBuilder;
import org.springframework.batch.item.file.transform.BeanWrapperFieldExtractor;
import org.springframework.batch.item.file.transform.DelimitedLineAggregator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.FileSystemResource;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.transaction.PlatformTransactionManager;

import jakarta.persistence.EntityManagerFactory;
import java.io.File;
import java.util.HashMap;
import java.util.Map;

/**
 * PartitionedReportJob — covers:
 * <ul>
 *   <li>Partitioning by transaction ID range (RangePartitioner)</li>
 *   <li>ThreadPoolTaskExecutor for parallel partition execution</li>
 *   <li>JpaPagingItemReader in worker steps</li>
 *   <li>FlatFileItemWriter per partition (separate output files)</li>
 * </ul>
 *
 * The master step partitions the transaction ID range into N slices;
 * each worker step processes its slice in a separate thread.
 */
@Configuration
public class PartitionedReportJobConfig {

    @Autowired private BatchProperties batchProperties;
    @Autowired private JobExecutionLoggingListener jobListener;
    @Autowired private StepExecutionLoggingListener stepListener;
    @Autowired private TransactionRepository transactionRepository;

    // ── Range Partitioner ─────────────────────────────────────────────────────

    /**
     * Splits the full ID range of the transactions table into gridSize partitions.
     * Each partition gets {minId, maxId} in its ExecutionContext.
     */
    @Bean
    public Partitioner transactionRangePartitioner() {
        return gridSize -> {
            Map<String, ExecutionContext> partitions = new HashMap<>();
            long minId = transactionRepository.findMinId().orElse(1L);
            long maxId = transactionRepository.findMaxId().orElse(minId);
            long range = (maxId - minId) / gridSize + 1;

            for (int i = 0; i < gridSize; i++) {
                ExecutionContext ctx = new ExecutionContext();
                long partMin = minId + i * range;
                long partMax = Math.min(partMin + range - 1, maxId);
                ctx.putLong("minId", partMin);
                ctx.putLong("maxId", partMax);
                ctx.putString("partitionNumber", String.valueOf(i));
                partitions.put("partition" + i, ctx);
            }
            return partitions;
        };
    }

    // ── Step-scoped Reader & Writer ───────────────────────────────────────────

    /**
     * Step-scoped reader: each partition thread gets its own instance,
     * bound to that partition's {minId, maxId} from the ExecutionContext.
     */
    @Bean
    @StepScope
    public JpaPagingItemReader<Transaction> partitionTransactionReader(
            EntityManagerFactory emf,
            @Value("#{stepExecutionContext['minId']}") Long minId,
            @Value("#{stepExecutionContext['maxId']}") Long maxId) {

        Map<String, Object> params = new HashMap<>();
        params.put("minId", minId != null ? minId : 0L);
        params.put("maxId", maxId != null ? maxId : Long.MAX_VALUE);

        return new JpaPagingItemReaderBuilder<Transaction>()
                .name("partitionTransactionReader")
                .entityManagerFactory(emf)
                .queryString("SELECT t FROM Transaction t WHERE t.id BETWEEN :minId AND :maxId ORDER BY t.id")
                .parameterValues(params)
                .pageSize(batchProperties.getChunkSize())
                .build();
    }

    /**
     * Step-scoped writer: each partition writes to its own file to avoid
     * concurrent write conflicts.
     */
    @Bean
    @StepScope
    public FlatFileItemWriter<Transaction> partitionTransactionWriter(
            @Value("#{stepExecutionContext['partitionNumber']}") String partitionNumber) {

        BeanWrapperFieldExtractor<Transaction> extractor = new BeanWrapperFieldExtractor<>();
        extractor.setNames(new String[]{
                "referenceNumber", "customerId", "customerName",
                "amount", "currency", "status", "transactionDate", "channel"
        });
        DelimitedLineAggregator<Transaction> aggregator = new DelimitedLineAggregator<>();
        aggregator.setDelimiter(",");
        aggregator.setFieldExtractor(extractor);

        File outputDir = new File(System.getProperty("java.io.tmpdir"), "batch-output");
        outputDir.mkdirs();

        String suffix = partitionNumber != null ? partitionNumber : "unknown";
        return new FlatFileItemWriterBuilder<Transaction>()
                .name("partitionTransactionWriter")
                .resource(new FileSystemResource(new File(outputDir, "transactions-partition-" + suffix + ".csv")))
                .headerCallback(w -> w.write(
                        "referenceNumber,customerId,customerName,amount,currency,status,transactionDate,channel"))
                .lineAggregator(aggregator)
                .shouldDeleteIfExists(true)
                .build();
    }

    // ── Worker Step ───────────────────────────────────────────────────────────

    /**
     * Worker step: scoped to a partition; reads IDs between minId..maxId.
     */
    @Bean
    public Step transactionPartitionWorkerStep(
            JobRepository jobRepository,
            PlatformTransactionManager txManager,
            JpaPagingItemReader<Transaction> partitionTransactionReader,
            FlatFileItemWriter<Transaction> partitionTransactionWriter) {

        return new StepBuilder("transactionPartitionWorkerStep", jobRepository)
                .<Transaction, Transaction>chunk(batchProperties.getChunkSize(), txManager)
                .reader(partitionTransactionReader)
                .writer(partitionTransactionWriter)
                .listener(stepListener)
                .build();
    }

    // ── Master Step ───────────────────────────────────────────────────────────

    @Bean
    public Step transactionPartitionMasterStep(
            JobRepository jobRepository,
            Step transactionPartitionWorkerStep,
            @Qualifier("batchTaskExecutor") ThreadPoolTaskExecutor batchTaskExecutor) {

        return new StepBuilder("transactionPartitionMasterStep", jobRepository)
                .partitioner("transactionPartitionWorkerStep", transactionRangePartitioner())
                .step(transactionPartitionWorkerStep)
                .gridSize(batchProperties.getPartitionGridSize())
                .taskExecutor(batchTaskExecutor)
                .build();
    }

    // ── Job ───────────────────────────────────────────────────────────────────

    @Bean
    public Job partitionedReportJob(JobRepository jobRepository,
                                    Step transactionPartitionMasterStep) {
        return new JobBuilder("partitionedReportJob", jobRepository)
                .incrementer(new RunIdIncrementer())
                .listener(jobListener)
                .start(transactionPartitionMasterStep)
                .build();
    }
}
