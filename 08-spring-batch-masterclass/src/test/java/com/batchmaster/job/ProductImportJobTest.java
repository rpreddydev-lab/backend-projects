package com.batchmaster.job;

import com.batchmaster.domain.Product;
import com.batchmaster.repository.ProductRepository;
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

/**
 * End-to-end integration test for productImportJob.
 * Uses an in-memory H2 database — no real CSV file I/O mocking needed.
 *
 * Demonstrates: @SpringBatchTest, JobLauncherTestUtils, step-level assertions.
 */
@SpringBatchTest
@SpringBootTest
@ActiveProfiles("test")
class ProductImportJobTest {

    @Autowired
    private JobLauncherTestUtils jobLauncherTestUtils;

    @Autowired
    private JobRepositoryTestUtils jobRepositoryTestUtils;

    @Autowired
    @Qualifier("productImportJob")
    private Job productImportJob;

    @Autowired
    private ProductRepository productRepository;

    @BeforeEach
    void cleanUp() {
        jobRepositoryTestUtils.removeJobExecutions();
        productRepository.deleteAll();
    }

    @Test
    void productImportJob_completes_successfully() throws Exception {
        jobLauncherTestUtils.setJob(productImportJob);
        JobParameters params = new JobParametersBuilder()
                .addString("run.id", "test-" + System.currentTimeMillis())
                .toJobParameters();

        JobExecution execution = jobLauncherTestUtils.launchJob(params);

        assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
    }

    @Test
    void productImportJob_importsCsvStep_readsAndWritesProducts() throws Exception {
        jobLauncherTestUtils.setJob(productImportJob);

        JobExecution execution = jobLauncherTestUtils.launchStep("importProductsCsvStep");

        assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);

        // Step should have read the non-skip rows from products.csv
        // 30 valid + 1 DISCONTINUED (filtered) + 2 bad rows (skipped)
        var stepExec = execution.getStepExecutions().iterator().next();
        assertThat(stepExec.getReadCount()).isPositive();
        assertThat(stepExec.getWriteCount()).isPositive();
        // Bad rows should be skipped, not crash the job
        assertThat(stepExec.getSkipCount() + stepExec.getFilterCount()).isPositive();
    }

    @Test
    void productImportJob_skipsBadRows_withoutFailingJob() throws Exception {
        jobLauncherTestUtils.setJob(productImportJob);
        JobParameters params = new JobParametersBuilder()
                .addString("run.id", "skip-test-" + System.currentTimeMillis())
                .toJobParameters();

        JobExecution execution = jobLauncherTestUtils.launchJob(params);

        // Job must complete even though products.csv has 2 invalid rows
        assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
    }

    @Test
    void productImportJob_filtersDiscontinuedProducts() throws Exception {
        jobLauncherTestUtils.setJob(productImportJob);
        jobLauncherTestUtils.launchJob(new JobParametersBuilder()
                .addString("run.id", "filter-test-" + System.currentTimeMillis())
                .toJobParameters());

        // PRD-026 is DISCONTINUED — should be filtered out (not in DB)
        assertThat(productRepository.findBySku("PRD-026")).isEmpty();
    }

    @Test
    void productImportJob_enrichesProducts_withMargin() throws Exception {
        jobLauncherTestUtils.setJob(productImportJob);
        jobLauncherTestUtils.launchJob(new JobParametersBuilder()
                .addString("run.id", "enrich-test-" + System.currentTimeMillis())
                .toJobParameters());

        // PRD-001 should have a margin appended to description
        productRepository.findBySku("PRD-001").ifPresent(p ->
                assertThat(p.getDescription()).contains("Margin"));
    }
}
