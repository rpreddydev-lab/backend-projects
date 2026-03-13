package com.batchmaster.job;

import com.batchmaster.domain.Customer;
import com.batchmaster.domain.StagingTransaction;
import com.batchmaster.domain.Transaction;
import com.batchmaster.repository.CustomerRepository;
import com.batchmaster.repository.StagingTransactionRepository;
import com.batchmaster.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.test.JobLauncherTestUtils;
import org.springframework.batch.test.context.SpringBatchTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBatchTest
@SpringBootTest
@ActiveProfiles("test")
class TransactionStagingJobTest {

    @Autowired private JobLauncherTestUtils jobLauncherTestUtils;

    @Autowired
    @Qualifier("transactionStagingJob")
    private Job transactionStagingJob;

    @Autowired private StagingTransactionRepository stagingRepo;
    @Autowired private TransactionRepository transactionRepo;
    @Autowired private CustomerRepository customerRepo;

    @Autowired private org.springframework.batch.test.JobRepositoryTestUtils jobRepositoryTestUtils;

    @BeforeEach
    void seedData() {
        jobRepositoryTestUtils.removeJobExecutions();
        transactionRepo.deleteAll();
        // Ensure a known customer exists
        if (customerRepo.findByEmail("test.staging@example.com").isEmpty()) {
            Customer c = new Customer();
            c.setFirstName("Test");
            c.setLastName("Staging");
            c.setEmail("test.staging@example.com");
            c.setStatus("ACTIVE");
            c.setTier("BRONZE");
            c.setTotalPurchases(BigDecimal.ZERO);
            customerRepo.save(c);
        }

        // Seed some staging rows
        stagingRepo.deleteAll();
        for (int i = 1; i <= 5; i++) {
            StagingTransaction st = new StagingTransaction();
            st.setReferenceNumber("STAGING-" + i);
            st.setCustomerEmail("test.staging@example.com");
            st.setProductSku("PRD-00" + i);
            st.setAmount(BigDecimal.valueOf(10.00 * i));
            st.setCurrency("USD");
            st.setStatus("COMPLETED");
            st.setPaymentMethod("CREDIT_CARD");
            st.setTransactionDate(LocalDate.of(2024, 3, i));
            st.setChannel("ONLINE");
            st.setProcessed(false);
            stagingRepo.save(st);
        }
    }

    @Test
    void transactionStagingJob_migratesStagingToTransactions() throws Exception {
        jobLauncherTestUtils.setJob(transactionStagingJob);
        JobExecution execution = jobLauncherTestUtils.launchJob(
                new JobParametersBuilder()
                        .addString("run.id", "staging-" + System.currentTimeMillis())
                        .toJobParameters());

        assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);

        // Verify transactions were created
        List<Transaction> transactions = transactionRepo.findAll();
        assertThat(transactions).isNotEmpty();

        // Verify they reference the right customer
        transactions.stream()
                .filter(t -> t.getReferenceNumber() != null &&
                             t.getReferenceNumber().startsWith("STAGING-"))
                .forEach(t -> assertThat(t.getCustomerName()).isEqualTo("Test Staging"));
    }

    @Test
    void transactionStagingJob_step2_clearsProcessedStagingRows() throws Exception {
        jobLauncherTestUtils.setJob(transactionStagingJob);
        jobLauncherTestUtils.launchJob(
                new JobParametersBuilder()
                        .addString("run.id", "clean-" + System.currentTimeMillis())
                        .toJobParameters());

        // After step 2, processed staging rows should be deleted
        long remaining = stagingRepo.countByProcessed(false);
        assertThat(remaining).isZero();
    }
}
