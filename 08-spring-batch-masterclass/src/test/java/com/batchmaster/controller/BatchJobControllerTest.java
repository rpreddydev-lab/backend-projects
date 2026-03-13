package com.batchmaster.controller;

import com.batchmaster.domain.BatchJobLog;
import com.batchmaster.service.BatchJobService;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobInstance;
import org.springframework.batch.core.JobParameters;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(BatchJobController.class)
class BatchJobControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private BatchJobService batchJobService;

    @Test
    void listJobs_returnsRegisteredJobNames() throws Exception {
        when(batchJobService.getRegisteredJobNames())
                .thenReturn(Set.of("productImportJob", "customerImportJob", "dailyReportJob"));

        mockMvc.perform(get("/api/batch/jobs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasItems("productImportJob", "customerImportJob")));
    }

    @Test
    void launchJob_validJob_returnsAccepted() throws Exception {
        JobExecution execution = mockJobExecution(1L, "productImportJob", BatchStatus.STARTED);
        when(batchJobService.launchJob(eq("productImportJob"), any())).thenReturn(execution);

        mockMvc.perform(post("/api/batch/jobs/productImportJob/launch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.executionId").value(1))
                .andExpect(jsonPath("$.status").value("STARTED"));
    }

    @Test
    void launchJob_unknownJob_returns404() throws Exception {
        when(batchJobService.launchJob(eq("unknownJob"), any()))
                .thenThrow(new org.springframework.beans.BeansException("not found") {});

        mockMvc.perform(post("/api/batch/jobs/unknownJob/launch")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound());
    }

    @Test
    void getJobStatus_returnsLatestExecution() throws Exception {
        JobExecution execution = mockJobExecution(2L, "dailyReportJob", BatchStatus.COMPLETED);
        when(batchJobService.getLastJobExecution("dailyReportJob")).thenReturn(execution);

        mockMvc.perform(get("/api/batch/jobs/dailyReportJob/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.executionId").value(2));
    }

    @Test
    void getJobStatus_noExecution_returns404() throws Exception {
        when(batchJobService.getLastJobExecution("unknownJob")).thenReturn(null);

        mockMvc.perform(get("/api/batch/jobs/unknownJob/status"))
                .andExpect(status().isNotFound());
    }

    @Test
    void stopExecution_returnsStopped() throws Exception {
        when(batchJobService.stopJob(42L)).thenReturn(true);

        mockMvc.perform(post("/api/batch/executions/42/stop"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stopped").value(true))
                .andExpect(jsonPath("$.executionId").value(42));
    }

    @Test
    void restartExecution_returnsNewExecutionId() throws Exception {
        when(batchJobService.restartJob(5L)).thenReturn(6L);

        mockMvc.perform(post("/api/batch/executions/5/restart"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.newExecutionId").value(6))
                .andExpect(jsonPath("$.originalExecutionId").value(5));
    }

    @Test
    void getLogs_returnsAllLogs() throws Exception {
        BatchJobLog log1 = new BatchJobLog();
        log1.setJobName("productImportJob");
        log1.setStatus("COMPLETED");
        when(batchJobService.getJobLogs(null)).thenReturn(List.of(log1));

        mockMvc.perform(get("/api/batch/logs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].jobName").value("productImportJob"));
    }

    @Test
    void getLogsByJob_returnsFilteredLogs() throws Exception {
        BatchJobLog log1 = new BatchJobLog();
        log1.setJobName("customerImportJob");
        log1.setStatus("FAILED");
        when(batchJobService.getJobLogs("customerImportJob")).thenReturn(List.of(log1));

        mockMvc.perform(get("/api/batch/logs/customerImportJob"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("FAILED"));
    }

    // ── Helpers ────────────────────────────────────────────────────────────────

    private JobExecution mockJobExecution(Long id, String jobName, BatchStatus status) {
        JobInstance instance = new JobInstance(id, jobName);
        JobExecution execution = new JobExecution(instance, id, new JobParameters());
        execution.setStatus(status);
        return execution;
    }
}
