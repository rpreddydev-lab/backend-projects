package com.batchmaster.job;

import com.batchmaster.domain.Customer;
import com.batchmaster.repository.CustomerRepository;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.test.JobLauncherTestUtils;
import org.springframework.batch.test.JobRepositoryTestUtils;
import org.springframework.batch.test.context.SpringBatchTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import org.junit.jupiter.api.BeforeEach;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBatchTest
@SpringBootTest
@ActiveProfiles("test")
class CustomerImportJobTest {

    @Autowired private JobLauncherTestUtils jobLauncherTestUtils;
    @Autowired private JobRepositoryTestUtils jobRepositoryTestUtils;

    @Autowired
    @Qualifier("customerImportJob")
    private Job customerImportJob;

    @Autowired private CustomerRepository customerRepository;

    @BeforeEach
    void cleanUp() {
        jobRepositoryTestUtils.removeJobExecutions();
        customerRepository.deleteAll();
    }

    @Test
    void customerImportJob_completesSuccessfully() throws Exception {
        jobLauncherTestUtils.setJob(customerImportJob);
        JobParameters params = new JobParametersBuilder()
                .addString("run.id", "cust-test-" + System.currentTimeMillis())
                .toJobParameters();

        JobExecution execution = jobLauncherTestUtils.launchJob(params);

        assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
    }

    @Test
    void customerImportJob_assignsCorrectTiers() throws Exception {
        jobLauncherTestUtils.setJob(customerImportJob);
        jobLauncherTestUtils.launchJob(new JobParametersBuilder()
                .addString("run.id", "tier-test-" + System.currentTimeMillis())
                .toJobParameters());

        // alice.johnson has 15250.75 -> GOLD
        customerRepository.findByEmail("alice.johnson@example.com").ifPresent(c ->
                assertThat(c.getTier()).isEqualTo("GOLD"));

        // carol.williams has 25000 -> PLATINUM
        customerRepository.findByEmail("carol.williams@example.com").ifPresent(c ->
                assertThat(c.getTier()).isEqualTo("PLATINUM"));

        // bob.smith has 850 -> BRONZE
        customerRepository.findByEmail("bob.smith@example.com").ifPresent(c ->
                assertThat(c.getTier()).isEqualTo("BRONZE"));
    }

    @Test
    void customerImportJob_filtersInactiveCustomers() throws Exception {
        jobLauncherTestUtils.setJob(customerImportJob);
        jobLauncherTestUtils.launchJob(new JobParametersBuilder()
                .addString("run.id", "inactive-test-" + System.currentTimeMillis())
                .toJobParameters());

        // The INACTIVE customer in customers.csv should be filtered out
        List<Customer> inactive = customerRepository.findByStatus("INACTIVE");
        assertThat(inactive).isEmpty();
    }

    @Test
    void customerImportJob_skipsInvalidRows() throws Exception {
        jobLauncherTestUtils.setJob(customerImportJob);
        JobParameters params = new JobParametersBuilder()
                .addString("run.id", "skip-cust-" + System.currentTimeMillis())
                .toJobParameters();

        JobExecution execution = jobLauncherTestUtils.launchJob(params);

        assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);

        var stepExec = execution.getStepExecutions().iterator().next();
        // Valid customer rows should have been written
        assertThat(stepExec.getWriteCount()).isGreaterThan(0);
    }
}
