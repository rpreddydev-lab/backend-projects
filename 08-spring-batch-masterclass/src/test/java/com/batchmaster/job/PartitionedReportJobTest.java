package com.batchmaster.job;

import com.batchmaster.domain.Customer;
import com.batchmaster.domain.Transaction;
import com.batchmaster.repository.CustomerRepository;
import com.batchmaster.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.core.StepExecution;
import org.springframework.batch.test.JobLauncherTestUtils;
import org.springframework.batch.test.context.SpringBatchTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBatchTest
@SpringBootTest
@ActiveProfiles("test")
class PartitionedReportJobTest {

    @Autowired private JobLauncherTestUtils jobLauncherTestUtils;

    @Autowired
    @Qualifier("partitionedReportJob")
    private Job partitionedReportJob;

    @Autowired private TransactionRepository transactionRepo;
    @Autowired private CustomerRepository customerRepo;
    @Autowired private org.springframework.batch.test.JobRepositoryTestUtils jobRepositoryTestUtils;

    @BeforeEach
    void seedTransactions() {
        jobRepositoryTestUtils.removeJobExecutions();
        transactionRepo.deleteAll();

        // Create a test customer
        Customer c;
        if (customerRepo.findByEmail("partition@example.com").isEmpty()) {
            c = new Customer();
            c.setFirstName("Partition");
            c.setLastName("Test");
            c.setEmail("partition@example.com");
            c.setStatus("ACTIVE");
            c.setTier("GOLD");
            c.setTotalPurchases(BigDecimal.valueOf(9000));
            c = customerRepo.save(c);
        } else {
            c = customerRepo.findByEmail("partition@example.com").get();
        }

        // Seed 20 transactions for the partitioner to divide up
        for (int i = 1; i <= 20; i++) {
            Transaction t = new Transaction();
            t.setReferenceNumber("PART-TXN-" + String.format("%03d", i));
            t.setCustomerId(c.getId());
            t.setCustomerName("Partition Test");
            t.setProductSku("PRD-00" + (i % 10 + 1));
            t.setProductName("Product " + i);
            t.setAmount(BigDecimal.valueOf(100.0 * i));
            t.setTaxAmount(BigDecimal.valueOf(8.0 * i));
            t.setDiscountAmount(BigDecimal.ZERO);
            t.setCurrency("USD");
            t.setStatus("COMPLETED");
            t.setPaymentMethod("CREDIT_CARD");
            t.setTransactionDate(LocalDate.of(2024, 1, (i % 28) + 1));
            t.setChannel("ONLINE");
            transactionRepo.save(t);
        }
    }

    @Test
    void partitionedReportJob_completesSuccessfully() throws Exception {
        jobLauncherTestUtils.setJob(partitionedReportJob);
        JobExecution execution = jobLauncherTestUtils.launchJob(
                new JobParametersBuilder()
                        .addString("run.id", "part-" + System.currentTimeMillis())
                        .toJobParameters());

        assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
    }

    @Test
    void partitionedReportJob_allPartitionsComplete() throws Exception {
        jobLauncherTestUtils.setJob(partitionedReportJob);
        JobExecution execution = jobLauncherTestUtils.launchJob(
                new JobParametersBuilder()
                        .addString("run.id", "parts-check-" + System.currentTimeMillis())
                        .toJobParameters());

        assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);

        Collection<StepExecution> stepExecutions = execution.getStepExecutions();
        assertThat(stepExecutions).isNotEmpty();

        // Every step should be COMPLETED (no partial failures)
        stepExecutions.forEach(step ->
                assertThat(step.getStatus())
                        .describedAs("Step %s should be COMPLETED", step.getStepName())
                        .isEqualTo(BatchStatus.COMPLETED));
    }

    @Test
    void partitionedReportJob_totalReadCountEqualsSeededTransactions() throws Exception {
        jobLauncherTestUtils.setJob(partitionedReportJob);
        JobExecution execution = jobLauncherTestUtils.launchJob(
                new JobParametersBuilder()
                        .addString("run.id", "count-" + System.currentTimeMillis())
                        .toJobParameters());

        // Sum only the worker (leaf) partition steps, not the master step.
        // The master step aggregates counts from its children, so including it
        // would double-count. Filter by step name containing "partition0/1/..." pattern.
        long totalRead = execution.getStepExecutions().stream()
                .filter(s -> !s.getStepName().equals("transactionPartitionMasterStep"))
                .mapToLong(StepExecution::getReadCount)
                .sum();

        assertThat(totalRead).isEqualTo(20);
    }
}
