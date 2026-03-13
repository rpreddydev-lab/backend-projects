# 08 — Spring Batch Masterclass

## What Is This Project?

A Spring Boot application that demonstrates **Spring Batch 5** — the enterprise framework for processing large volumes of data reliably. The application defines five production-ready batch jobs: importing customers from CSV, importing products (with multi-resource support), staging and promoting financial transactions, generating daily reports, and processing transactions in parallel using partitioning. Every job is launchable on demand through a REST API and every execution is tracked in both the Spring Batch `JobRepository` and a custom `BatchJobLog` table.

---

## Why Does It Exist?

Batch processing has unique reliability requirements that regular REST endpoints can't provide: restartability from the point of failure, chunk-level transactions, skip/retry without aborting the whole job, and parallel processing of huge data sets. Getting all of these right from scratch is hard.

| Common Problem | Solution Shown Here |
|---|---|
| A CSV import with 100,000 rows fails at row 50,000 — re-process all? | Spring Batch restart from last committed chunk (chunk = unit of transaction) |
| One bad row kills the whole job | `faultTolerant().skip(Exception.class).skipLimit(10)` |
| Transient DB deadlock mid-step | `.retry(DeadlockLoserDataAccessException.class).retryLimit(3)` |
| Processing 10M rows takes 2 hours single-threaded | `Partitioner` splits by ID range → N threads run in parallel |
| Need to read multiple CSV files in one step | `MultiResourceItemReader` with glob pattern |
| Different input types need different processing | `CompositeItemProcessor` chains multiple `ItemProcessor`s |
| Write to both DB and CSV in one step | `CompositeItemWriter` fans out to multiple writers |
| Can't see what's happening in a running job | REST API + `BatchJobLog` + Spring Batch `JobRepository` metadata |

---

## How Is It Implemented?

```
REST Request
     │
     ▼
BatchJobController ──► BatchJobService ──► JobLauncher
                                               │
                         ┌─────────────────────┼────────────────────────┐
                         ▼                     ▼                        ▼
               CustomerImportJob      ProductImportJob        PartitionedReportJob
                         │                     │                        │
               ┌─────────┴──────┐    ┌─────────┴──────┐    ┌───────────┴──────────┐
               ▼                ▼    ▼                ▼    Master Step          Worker Steps (N)
          FlatFile           Composite Multi            JPA    Partitioner ──► JpaPagingReader
          Reader             Writer   Resource          Writer RangePartition     FlatFileWriter
          (CSV)              (JPA +   Reader                                      (per partition)
                              CSV)
                         │
               Processor Pipeline:
               CustomerTierEnrichment → validation → enrichment
               ProductValidating → ProductEnrichment (Composite)

All Jobs → JobExecutionLoggingListener → BatchJobLog → H2
           StepExecutionLoggingListener
           SkipLoggingListener
```

### Architecture layers

1. **Job config classes** (`job/` package) — define the Spring Batch `Job` and `Step` beans using the Spring Batch 5 `JobBuilder`/`StepBuilder` API.
2. **Reader config classes** (`reader/` package) — define `ItemReader` beans: `FlatFileItemReader`, `JdbcCursorItemReader`, `JpaPagingItemReader`, `MultiResourceItemReader`.
3. **Processor classes** (`processor/` package) — implement `ItemProcessor<I,O>` for transformation and filtering. Chained with `CompositeItemProcessor`.
4. **Writer config classes** (`writer/` package) — define `ItemWriter` beans: `JpaItemWriter`, `JdbcBatchItemWriter`, `FlatFileItemWriter`, `CompositeItemWriter`.
5. **Listener classes** (`listener/` package) — `JobExecutionListener`, `StepExecutionListener`, `SkipListener` for observability.
6. **REST layer** — `BatchJobController` + `BatchJobService` wrap the Spring Batch `JobLauncher` and `JobExplorer` APIs.

---

## Table of Contents

- [Technology Stack](#technology-stack)
- [Project Structure](#project-structure)
- [The Five Batch Jobs](#the-five-batch-jobs)
- [Core Concepts](#core-concepts)
  - [1. Chunk-Oriented Processing](#1-chunk-oriented-processing)
  - [2. FlatFileItemReader — CSV Ingestion](#2-flatfileitemreader--csv-ingestion)
  - [3. MultiResourceItemReader — Glob Pattern](#3-multiresourceitemreader--glob-pattern)
  - [4. JpaPagingItemReader — Database Source](#4-jpapagingitemreader--database-source)
  - [5. ItemProcessor — Filtering and Enrichment](#5-itemprocessor--filtering-and-enrichment)
  - [6. CompositeItemProcessor — Chaining Processors](#6-compositeitemprocessor--chaining-processors)
  - [7. JpaItemWriter and JdbcBatchItemWriter](#7-jpaitemwriter-and-jdbcbatchitemwriter)
  - [8. CompositeItemWriter — Fan-Out Writes](#8-compositeitemwriter--fan-out-writes)
  - [9. Skip Policy](#9-skip-policy)
  - [10. Retry Policy](#10-retry-policy)
  - [11. Partitioned Step — Parallel Processing](#11-partitioned-step--parallel-processing)
  - [12. @StepScope — Per-Partition Beans](#12-stepscope--per-partition-beans)
  - [13. Job Listeners](#13-job-listeners)
  - [14. REST-Launched Jobs](#14-rest-launched-jobs)
- [REST API Reference](#rest-api-reference)
- [Running the Application](#running-the-application)
- [Running the Tests](#running-the-tests)
- [Configuration Reference](#configuration-reference)
- [Key Learning Points](#key-learning-points)

---

## Technology Stack

| Dependency | Version | Purpose |
|---|---|---|
| Spring Boot | 3.2.3 | Framework foundation |
| Spring Batch 5 | Built-in | Job/Step orchestration, chunk processing |
| Spring Data JPA | Built-in | `JpaItemWriter`, entity persistence |
| H2 Database | 2.x | Embedded DB for both app data and Batch metadata |
| Lombok | 1.18.x | Boilerplate reduction |
| Bean Validation (Jakarta) | 3.x | `ProductValidatingProcessor` |
| JUnit 5 | Built-in | Unit + integration tests |
| Spring Batch Test | Built-in | `JobLauncherTestUtils`, `AssertFile` |

---

## Project Structure

```
08-spring-batch-masterclass/
├── src/main/java/com/batchmaster/
│   ├── BatchMasterApplication.java                 # @SpringBootApplication, @EnableBatchProcessing
│   ├── config/
│   │   ├── AppConfig.java                          # Validator bean, TaskExecutor for partitioning
│   │   └── BatchProperties.java                    # @ConfigurationProperties: chunkSize, skipLimit, etc.
│   ├── controller/
│   │   └── BatchJobController.java                 # REST API (/api/batch)
│   ├── domain/
│   │   ├── BatchJobLog.java                        # Custom execution history entity
│   │   ├── Customer.java                           # @Entity: customer data model
│   │   ├── Product.java                            # @Entity: product data model with @NotNull
│   │   ├── StagingTransaction.java                 # @Entity: raw transaction staging table
│   │   └── Transaction.java                        # @Entity: promoted/enriched transaction
│   ├── job/
│   │   ├── CustomerImportJobConfig.java            # Job: CSV → Customer (retry + skip)
│   │   ├── ProductImportJobConfig.java             # Job: CSV → Product (multi-resource + composite processor)
│   │   ├── TransactionStagingJobConfig.java        # Job: stage raw transactions from DB
│   │   ├── DailyReportJobConfig.java               # Job: DB → report CSV
│   │   ├── PartitionedReportJobConfig.java         # Job: parallel partitioned processing
│   │   └── TransactionRowMapper.java               # JDBC RowMapper for Transaction
│   ├── listener/
│   │   ├── JobExecutionLoggingListener.java        # JobExecutionListener: log start/end
│   │   ├── StepExecutionLoggingListener.java       # StepExecutionListener: log step metrics
│   │   └── SkipLoggingListener.java                # SkipListener: log skipped items + reasons
│   ├── processor/
│   │   ├── CustomerTierEnrichmentProcessor.java    # Enrich customer tier based on purchases
│   │   ├── ProductValidatingProcessor.java         # Bean Validation + filter DISCONTINUED
│   │   ├── ProductEnrichmentProcessor.java         # Enrich product category/margin
│   │   ├── TransactionEnrichmentProcessor.java     # Enrich transaction type/fee
│   │   └── CompositeProductProcessorConfig.java    # Chains Validate → Enrich
│   ├── reader/
│   │   ├── CustomerItemReaderConfig.java           # FlatFileItemReader (customers.csv)
│   │   ├── ProductItemReaderConfig.java            # FlatFileItemReader + MultiResourceItemReader
│   │   ├── DatabaseItemReaderConfig.java           # JdbcCursorItemReader
│   │   ├── TransactionItemReaderConfig.java        # JpaPagingItemReader
│   │   ├── CustomerFieldSetMapper.java             # Custom date parsing FieldSetMapper
│   │   └── StagingTransactionRowMapper.java        # JDBC RowMapper
│   ├── repository/
│   │   ├── BatchJobLogRepository.java              # Spring Data JPA
│   │   ├── CustomerRepository.java
│   │   ├── ProductRepository.java
│   │   ├── StagingTransactionRepository.java
│   │   └── TransactionRepository.java              # findMinId / findMaxId for partitioner
│   ├── service/
│   │   └── BatchJobService.java                    # JobLauncher wrapper, status queries
│   └── util/
│       └── LocalDateXmlAdapter.java                # XML date adapter (for future JAXB use)
├── src/main/resources/
│   ├── application.yml
│   └── input/
│       ├── customers.csv                           # Sample input data
│       ├── products.csv
│       └── products_part*.csv                      # Multi-resource test data
└── src/test/java/com/batchmaster/
    ├── job/
    │   ├── CustomerImportJobTest.java              # End-to-end job test
    │   ├── ProductImportJobTest.java
    │   ├── PartitionedReportJobTest.java
    │   └── TransactionStagingJobTest.java
    └── processor/
        ├── ProductValidatingProcessorTest.java
        └── ProductEnrichmentProcessorTest.java
```

---

## The Five Batch Jobs

| Job Name | Trigger | What it does |
|---|---|---|
| `customerImportJob` | REST or startup | Reads `customers.csv`, enriches tier, writes to DB + audit CSV |
| `productImportJob` | REST | Reads single + multiple CSVs, validates + enriches, writes to DB |
| `transactionStagingJob` | REST | Reads raw rows from `STAGING_TRANSACTIONS`, promotes to `TRANSACTIONS` |
| `dailyReportJob` | REST | Reads `TRANSACTIONS` via JPA, writes summary CSV report |
| `partitionedReportJob` | REST | Splits `TRANSACTIONS` by ID range, processes N slices in parallel |

---

## Core Concepts

### 1. Chunk-Oriented Processing

The fundamental Spring Batch processing model: read N items, process them, write them as a batch, commit the transaction. If the write fails, only the current chunk is rolled back — not the whole job.

```
┌──────────────── CHUNK TRANSACTION ─────────────────────────┐
│  Read → Read → Read → ... (chunkSize items)                │
│                ↓                                           │
│  Process each item (filter/transform)                      │
│                ↓                                           │
│  Write entire chunk in one batch call                      │
│  COMMIT                                                    │
└────────────────────────────────────────────────────────────┘

If write fails → ROLLBACK this chunk → retry / skip / abort
Previous committed chunks are safe
```

```java
// CustomerImportJobConfig.java
return new StepBuilder("importCustomersCsvStep", jobRepository)
        .<Customer, Customer>chunk(batchProperties.getChunkSize(), txManager) // type: <INPUT, OUTPUT>
        .reader(customerCsvItemReader)
        .processor(customerTierEnrichmentProcessor)
        .writer(compositeCustomerWriter)
        .build();
```

The generic types `<I, O>` on `.chunk()` enforce that the reader produces type `I` and the processor/writer consume type `O`.

---

### 2. FlatFileItemReader — CSV Ingestion

```java
// CustomerItemReaderConfig.java
@Bean
public FlatFileItemReader<Customer> customerCsvItemReader() {
    return new FlatFileItemReaderBuilder<Customer>()
            .name("customerCsvItemReader")
            .resource(new ClassPathResource("input/customers.csv"))
            .linesToSkip(1)          // skip header row
            .delimited()
            .delimiter(",")
            .names("firstName", "lastName", "email", "phone",
                   "addressLine1", "city", "state", "postalCode", "country",
                   "dateOfBirth", "totalPurchases", "tier", "status")
            .fieldSetMapper(new CustomerFieldSetMapper())  // custom for date parsing
            .build();
}
```

**`CustomerFieldSetMapper`** manually parses `dateOfBirth` using `LocalDate.parse()` because `BeanWrapperFieldSetMapper` can't auto-convert `LocalDate` out of the box:

```java
// CustomerFieldSetMapper.java
public class CustomerFieldSetMapper implements FieldSetMapper<Customer> {
    @Override
    public Customer mapFieldSet(FieldSet fieldSet) throws BindException {
        Customer c = new Customer();
        c.setFirstName(fieldSet.readString("firstName"));
        // ...
        String dob = fieldSet.readString("dateOfBirth");
        if (dob != null && !dob.isBlank()) {
            c.setDateOfBirth(LocalDate.parse(dob.trim()));
        }
        return c;
    }
}
```

---

### 3. MultiResourceItemReader — Glob Pattern

Process all files matching a pattern in a single step:

```java
// ProductItemReaderConfig.java
@Bean
public MultiResourceItemReader<Product> multiResourceProductItemReader() throws IOException {
    Resource[] resources = ResourcePatternUtils
            .getResourcePatternResolver(new DefaultResourceLoader())
            .getResources("classpath:input/products_part*.csv");

    MultiResourceItemReader<Product> reader = new MultiResourceItemReader<>();
    reader.setResources(resources);
    reader.setDelegate(productCsvItemReader());  // underlying single-file reader
    return reader;
}
```

The delegate reader handles each file sequentially. `MultiResourceItemReader` transparently moves to the next resource when one is exhausted.

---

### 4. JpaPagingItemReader — Database Source

For reading large tables — uses `LIMIT/OFFSET` paging to avoid loading everything into memory:

```java
// PartitionedReportJobConfig.java
@Bean
@StepScope
public JpaPagingItemReader<Transaction> partitionTransactionReader(
        EntityManagerFactory emf,
        @Value("#{stepExecutionContext['minId']}") Long minId,
        @Value("#{stepExecutionContext['maxId']}") Long maxId) {

    return new JpaPagingItemReaderBuilder<Transaction>()
            .name("partitionTransactionReader")
            .entityManagerFactory(emf)
            .queryString("SELECT t FROM Transaction t WHERE t.id BETWEEN :minId AND :maxId ORDER BY t.id")
            .parameterValues(Map.of("minId", minId, "maxId", maxId))
            .pageSize(batchProperties.getChunkSize())
            .build();
}
```

**`@StepScope`** is critical here — it means this bean is created fresh for each step execution, so each partition thread gets its own reader bound to its own ID range.

---

### 5. ItemProcessor — Filtering and Enrichment

An `ItemProcessor` can **transform** (return a different object) or **filter** (return `null` to drop the item — it won't be written):

```java
// ProductValidatingProcessor.java
@Component
public class ProductValidatingProcessor implements ItemProcessor<Product, Product> {

    @Autowired private Validator validator;

    @Override
    public Product process(Product product) throws Exception {
        // FILTER: return null = silently drop this item (not a skip)
        if ("DISCONTINUED".equalsIgnoreCase(product.getStatus())) {
            return null;
        }

        // VALIDATE: throw exception = triggers skip policy
        Set<ConstraintViolation<Product>> violations = validator.validate(product);
        if (!violations.isEmpty()) {
            throw new IllegalArgumentException("Product validation failed: " + messages);
        }
        return product;
    }
}
```

**`null` vs exception:**
- Return `null` → item is **filtered** (not counted as skipped, no skip listener called)
- Throw exception → item is **skipped** (skip listener called, counted against skip limit)

---

### 6. CompositeItemProcessor — Chaining Processors

Run multiple processors in sequence. The output of one becomes the input of the next:

```java
// CompositeProductProcessorConfig.java
@Bean
public CompositeItemProcessor<Product, Product> compositeProductProcessor() throws Exception {
    CompositeItemProcessor<Product, Product> processor = new CompositeItemProcessor<>();
    processor.setDelegates(List.of(
            productValidatingProcessor,   // Step 1: validate + filter
            productEnrichmentProcessor    // Step 2: enrich category/margin
    ));
    processor.afterPropertiesSet();
    return processor;
}
```

---

### 7. JpaItemWriter and JdbcBatchItemWriter

**`JpaItemWriter`** — calls `entityManager.merge()` on each item in the chunk (upsert semantics):
```java
@Bean
public JpaItemWriter<Product> productJpaItemWriter() {
    JpaItemWriter<Product> writer = new JpaItemWriter<>();
    writer.setEntityManagerFactory(entityManagerFactory);
    return writer;
}
```

**`JdbcBatchItemWriter`** — uses `PreparedStatement` batching (faster than JPA for write-only scenarios):
```java
@Bean
public JdbcBatchItemWriter<Customer> customerJdbcItemWriter() {
    return new JdbcBatchItemWriterBuilder<Customer>()
            .itemSqlParameterSourceProvider(new BeanPropertyItemSqlParameterSourceProvider<>())
            .sql("INSERT INTO customers (...) VALUES (:firstName, :lastName, :email, ...)")
            .dataSource(dataSource)
            .build();
}
```

---

### 8. CompositeItemWriter — Fan-Out Writes

Write to multiple targets in the same step (e.g. DB + CSV audit file):

```java
// CompositeCustomerWriterConfig.java
@Bean
public CompositeItemWriter<Customer> compositeCustomerWriter() {
    CompositeItemWriter<Customer> writer = new CompositeItemWriter<>();
    writer.setDelegates(List.of(
            customerJdbcItemWriter,   // Write to H2 customers table
            customerAuditCsvWriter    // Write to audit CSV
    ));
    return writer;
}
```

Both delegates receive the **same chunk** of items. If either throws, the entire chunk transaction rolls back.

---

### 9. Skip Policy

Skip individual bad items without aborting the whole job:

```java
return new StepBuilder("importCustomersCsvStep", jobRepository)
        .<Customer, Customer>chunk(batchProperties.getChunkSize(), txManager)
        .reader(customerCsvItemReader)
        .processor(customerTierEnrichmentProcessor)
        .writer(compositeCustomerWriter)
        .faultTolerant()
            .skip(IllegalArgumentException.class)          // skip validation failures
            .skip(FlatFileParseException.class)            // skip unparseable rows
            .skipLimit(batchProperties.getSkipLimit())     // max skips before job fails
            .listener(skipListener)                        // logs each skipped item
        .build();
```

```java
// SkipLoggingListener.java
public class SkipLoggingListener<I, O> implements SkipListener<I, O> {

    @Override
    public void onSkipInRead(Throwable t) {
        log.warn("[skip:read] Skipped unreadable item: {}", t.getMessage());
    }

    @Override
    public void onSkipInProcess(I item, Throwable t) {
        log.warn("[skip:process] Skipped item {}: {}", item, t.getMessage());
    }

    @Override
    public void onSkipInWrite(O item, Throwable t) {
        log.warn("[skip:write] Skipped item on write {}: {}", item, t.getMessage());
    }
}
```

---

### 10. Retry Policy

Automatically retry failed chunk writes on transient errors:

```java
.faultTolerant()
    .retry(DeadlockLoserDataAccessException.class)  // retryable exception
    .retryLimit(batchProperties.getRetryLimit())    // max 3 attempts
    .skip(IllegalArgumentException.class)           // skip non-retryable
    .skipLimit(batchProperties.getSkipLimit())
```

**Retry vs Skip:**
- **Retry** — the chunk is re-processed from scratch up to `retryLimit` times. Use for transient errors (network glitch, deadlock).
- **Skip** — the offending item is permanently dropped. Use for data quality issues.

---

### 11. Partitioned Step — Parallel Processing

Splits a large data set into N independent slices that are processed in parallel:

```java
// PartitionedReportJobConfig.java

// 1. Custom Partitioner — defines the work slices
@Bean
public Partitioner transactionRangePartitioner() {
    return gridSize -> {
        Map<String, ExecutionContext> partitions = new HashMap<>();
        long minId = transactionRepository.findMinId().orElse(1L);
        long maxId = transactionRepository.findMaxId().orElse(minId);
        long range = (maxId - minId) / gridSize + 1;

        for (int i = 0; i < gridSize; i++) {
            ExecutionContext ctx = new ExecutionContext();
            ctx.putLong("minId", minId + i * range);
            ctx.putLong("maxId", Math.min(minId + (i + 1) * range - 1, maxId));
            ctx.putString("partitionNumber", String.valueOf(i));
            partitions.put("partition" + i, ctx);
        }
        return partitions;
    };
}

// 2. Master Step — uses the partitioner and a thread pool
@Bean
public Step masterPartitionStep(JobRepository jobRepository,
                                 Step workerStep,
                                 Partitioner partitioner,
                                 ThreadPoolTaskExecutor partitionExecutor) {
    return new StepBuilder("masterPartitionStep", jobRepository)
            .partitioner("workerStep", partitioner)
            .step(workerStep)
            .gridSize(4)                      // 4 partitions = 4 parallel threads
            .taskExecutor(partitionExecutor)
            .build();
}

// 3. Worker Step — processes one partition
@Bean
public Step workerStep(JobRepository jobRepository,
                        JpaPagingItemReader<Transaction> partitionTransactionReader,
                        FlatFileItemWriter<Transaction> partitionTransactionWriter,
                        PlatformTransactionManager txManager) {
    return new StepBuilder("workerStep", jobRepository)
            .<Transaction, Transaction>chunk(batchProperties.getChunkSize(), txManager)
            .reader(partitionTransactionReader)   // @StepScope — uses partition's minId/maxId
            .writer(partitionTransactionWriter)   // @StepScope — writes to partition-N.csv
            .build();
}
```

---

### 12. @StepScope — Per-Partition Beans

`@StepScope` creates a new bean instance **for each step execution** and binds `@Value("#{stepExecutionContext['key']}")` from the step's execution context:

```java
@Bean
@StepScope
public JpaPagingItemReader<Transaction> partitionTransactionReader(
        EntityManagerFactory emf,
        @Value("#{stepExecutionContext['minId']}") Long minId,
        @Value("#{stepExecutionContext['maxId']}") Long maxId) {
    // Each partition thread gets its OWN reader with its OWN minId/maxId
    // ...
}

@Bean
@StepScope
public FlatFileItemWriter<Transaction> partitionTransactionWriter(
        @Value("#{stepExecutionContext['partitionNumber']}") String partitionNumber) {
    // Each partition writes to its OWN file: transactions-partition-0.csv etc.
    return new FlatFileItemWriterBuilder<Transaction>()
            .name("partitionTransactionWriter")
            .resource(new FileSystemResource("output/transactions-partition-" + partitionNumber + ".csv"))
            // ...
            .build();
}
```

Without `@StepScope`, all partition threads would share one reader → incorrect results and concurrency issues.

---

### 13. Job Listeners

Hooks into the job/step lifecycle for logging and auditing:

```java
// JobExecutionLoggingListener.java
@Component
public class JobExecutionLoggingListener implements JobExecutionListener {

    @Override
    public void beforeJob(JobExecution jobExecution) {
        log.info("[JOB START] {} — params: {}", jobExecution.getJobInstance().getJobName(),
                jobExecution.getJobParameters());
        // Save to BatchJobLog
    }

    @Override
    public void afterJob(JobExecution jobExecution) {
        log.info("[JOB END] {} — status: {} — duration: {}ms",
                jobExecution.getJobInstance().getJobName(),
                jobExecution.getStatus(),
                Duration.between(jobExecution.getStartTime(), jobExecution.getEndTime()).toMillis());
        // Update BatchJobLog with final status
    }
}
```

```java
// StepExecutionLoggingListener.java
@Component
public class StepExecutionLoggingListener implements StepExecutionListener {

    @Override
    public void afterStep(StepExecution stepExecution) {
        log.info("[STEP END] {} — read: {} process: {} write: {} skip: {} filter: {}",
                stepExecution.getStepName(),
                stepExecution.getReadCount(),
                stepExecution.getProcessSkipCount(),
                stepExecution.getWriteCount(),
                stepExecution.getSkipCount(),
                stepExecution.getFilterCount());
    }
}
```

---

### 14. REST-Launched Jobs

Spring Batch jobs can be triggered via REST rather than on startup:

```java
// BatchJobService.java
public JobExecution launchJob(String jobName, Map<String, String> extraParams)
        throws JobInstanceAlreadyCompleteException, JobExecutionAlreadyRunningException,
               JobRestartException, JobParametersInvalidException {

    Job job = applicationContext.getBean(jobName, Job.class);

    JobParametersBuilder builder = new JobParametersBuilder();
    builder.addLong("run.id", System.currentTimeMillis()); // unique per launch
    if (extraParams != null) {
        extraParams.forEach(builder::addString);
    }

    return jobLauncher.run(job, builder.toJobParameters());
}
```

The `run.id` timestamp makes each launch unique so a `COMPLETED` job can be re-run (Spring Batch prevents re-running a job with identical parameters by default).

---

## REST API Reference

### Jobs

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/batch/jobs` | List all registered job bean names |
| `POST` | `/api/batch/jobs/{jobName}/launch` | Launch a job (body = optional extra params as JSON string map) |
| `GET` | `/api/batch/jobs/{jobName}/status` | Latest execution status for a job |
| `GET` | `/api/batch/jobs/{jobName}/executions` | List recent executions for a job |

### Executions

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/batch/executions/{id}` | Get execution details by ID |
| `POST` | `/api/batch/executions/{id}/stop` | Stop a running execution |
| `POST` | `/api/batch/executions/{id}/restart` | Restart a FAILED execution |

### Audit Logs

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/batch/logs` | List all app-level job logs |
| `GET` | `/api/batch/logs/{jobName}` | Logs for a specific job |

### Example usage

```bash
# Launch the customer import job
curl -X POST http://localhost:8080/api/batch/jobs/customerImportJob/launch \
  -H "Content-Type: application/json" \
  -d '{"inputFile": "input/customers.csv"}'

# Check status
curl http://localhost:8080/api/batch/jobs/customerImportJob/status

# Launch the partitioned report job
curl -X POST http://localhost:8080/api/batch/jobs/partitionedReportJob/launch

# List all jobs
curl http://localhost:8080/api/batch/jobs
```

---

## Running the Application

### Prerequisites

- Java 21
- Maven 3.9+

### Start

```bash
cd 08-spring-batch-masterclass
mvn spring-boot:run
```

The app starts on **port 8080**. Spring Batch creates its metadata tables (`BATCH_JOB_INSTANCE`, `BATCH_JOB_EXECUTION`, etc.) automatically in the embedded H2 database.

### H2 Console

`http://localhost:8080/h2-console`
- JDBC URL: `jdbc:h2:mem:batchdb`
- Username: `sa` / Password: *(empty)*

```sql
-- All batch job executions
SELECT * FROM BATCH_JOB_EXECUTION ORDER BY START_TIME DESC;

-- Step-level metrics (read/write/skip counts)
SELECT * FROM BATCH_STEP_EXECUTION ORDER BY START_TIME DESC;

-- Application-level job log
SELECT * FROM BATCH_JOB_LOG ORDER BY CREATED_AT DESC;
```

---

## Running the Tests

```bash
# All tests
mvn test

# Specific job tests
mvn test -Dtest=CustomerImportJobTest
mvn test -Dtest=PartitionedReportJobTest
mvn test -Dtest=ProductValidatingProcessorTest
```

### Test strategies

| Test | Approach | What it verifies |
|---|---|---|
| `CustomerImportJobTest` | `@SpringBatchTest` + `JobLauncherTestUtils` | Job completes COMPLETED, correct DB row count |
| `ProductImportJobTest` | `@SpringBatchTest` | Multi-resource read, skip counts |
| `PartitionedReportJobTest` | `@SpringBatchTest` | N output files created, total rows = input rows |
| `TransactionStagingJobTest` | `@SpringBatchTest` | Staging rows promoted correctly |
| `ProductValidatingProcessorTest` | Unit test | Valid product passes; invalid throws; DISCONTINUED filtered |
| `BatchJobControllerTest` | `@WebMvcTest` | Launch endpoint, status endpoint |

**`@SpringBatchTest`** auto-configures `JobLauncherTestUtils` and `JobRepositoryTestUtils`:
```java
@SpringBatchTest
@SpringBootTest
class CustomerImportJobTest {

    @Autowired private JobLauncherTestUtils jobLauncherTestUtils;
    @Autowired private CustomerRepository customerRepository;

    @Test
    void customerImportJobShouldCompleteSuccessfully() throws Exception {
        JobExecution execution = jobLauncherTestUtils.launchJob();

        assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
        assertThat(customerRepository.count()).isGreaterThan(0);
    }

    @Test
    void shouldSkipInvalidCustomers() throws Exception {
        JobExecution execution = jobLauncherTestUtils.launchJob();
        StepExecution step = execution.getStepExecutions().iterator().next();

        assertThat(step.getSkipCount()).isGreaterThanOrEqualTo(0);
    }
}
```

---

## Configuration Reference

```yaml
# src/main/resources/application.yml

spring:
  batch:
    jdbc:
      initialize-schema: always   # auto-create BATCH_* metadata tables
    job:
      enabled: false              # do NOT run all jobs on startup — launch via REST

batch:
  chunk-size: 100       # items per chunk/transaction
  skip-limit: 10        # max bad items before job fails
  retry-limit: 3        # max retries on transient DB errors
  grid-size: 4          # partitions for partitioned job
  output-dir: /tmp/batch-output   # base directory for CSV output files
```

---

## Key Learning Points

| Concept | Where to look | The insight |
|---|---|---|
| Chunk transaction boundaries | All `JobConfig` classes | Each chunk is one DB transaction — partial failures don't corrupt earlier chunks |
| `null` return from processor = filter | `ProductValidatingProcessor.java` | `null` silently drops item; throwing an exception triggers skip |
| `CompositeItemProcessor` | `CompositeProductProcessorConfig.java` | Chain multiple processors without changing job config |
| `CompositeItemWriter` | `CompositeCustomerWriterConfig.java` | Fan-out to DB + file in one step with shared transaction |
| Skip vs Retry | `CustomerImportJobConfig.java` | Skip = data problem (bad row). Retry = infrastructure problem (deadlock). |
| `@StepScope` | `PartitionedReportJobConfig.java` | Step-scoped beans get a fresh instance per execution with SpEL-injected partition params |
| `Partitioner` interface | `PartitionedReportJobConfig.java` | Returns `Map<String, ExecutionContext>` — one entry per partition; master step distributes these to worker threads |
| `RunIdIncrementer` | `ProductImportJobConfig.java` | Adds `run.id` timestamp so a `COMPLETED` job can be relaunched without "already complete" error |
| Spring Batch metadata tables | H2 console | `BATCH_JOB_EXECUTION`, `BATCH_STEP_EXECUTION` contain full execution history — no custom logging needed |
| `JobLauncherTestUtils` | All `*JobTest.java` | The standard Spring Batch test utility — launches a full job in test context and returns `JobExecution` |
