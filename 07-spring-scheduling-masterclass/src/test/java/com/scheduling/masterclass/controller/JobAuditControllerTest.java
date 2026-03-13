package com.scheduling.masterclass.controller;

import com.scheduling.masterclass.domain.JobExecutionLog;
import com.scheduling.masterclass.domain.JobExecutionLog.Status;
import com.scheduling.masterclass.service.JobAuditService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Slice tests for JobAuditController using @WebMvcTest.
 */
@WebMvcTest(JobAuditController.class)
@DisplayName("JobAuditController Tests")
class JobAuditControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private JobAuditService jobAuditService;

    private JobExecutionLog buildLog(String jobName, Status status) {
        JobExecutionLog log = JobExecutionLog.start(jobName, "test");
        if (status == Status.SUCCESS) log.complete();
        else if (status == Status.FAILED) log.fail("error");
        return log;
    }

    // ─── GET /api/jobs ────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /api/jobs should return all logs with 200")
    void getAllShouldReturn200() throws Exception {
        when(jobAuditService.findAll()).thenReturn(List.of(
                buildLog("job-a", Status.SUCCESS),
                buildLog("job-b", Status.FAILED)));

        mockMvc.perform(get("/api/jobs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    @DisplayName("GET /api/jobs returns empty list when no logs exist")
    void getAllShouldReturnEmptyList() throws Exception {
        when(jobAuditService.findAll()).thenReturn(List.of());

        mockMvc.perform(get("/api/jobs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    // ─── GET /api/jobs/{jobName} ──────────────────────────────────────────────

    @Test
    @DisplayName("GET /api/jobs/{jobName} should return logs for that job")
    void getByJobNameShouldFilter() throws Exception {
        when(jobAuditService.findByJobName("my-job"))
                .thenReturn(List.of(buildLog("my-job", Status.SUCCESS)));

        mockMvc.perform(get("/api/jobs/my-job"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].jobName").value("my-job"));
    }

    // ─── GET /api/jobs/status/{status} ───────────────────────────────────────

    @Test
    @DisplayName("GET /api/jobs/status/SUCCESS should return only SUCCESS logs")
    void getByStatusShouldFilter() throws Exception {
        when(jobAuditService.findByStatus(Status.SUCCESS))
                .thenReturn(List.of(buildLog("ok-job", Status.SUCCESS)));

        mockMvc.perform(get("/api/jobs/status/SUCCESS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("SUCCESS"));
    }

    // ─── GET /api/jobs/stats ──────────────────────────────────────────────────

    @Test
    @DisplayName("GET /api/jobs/stats should return stats map")
    void getStatsShouldReturnMap() throws Exception {
        when(jobAuditService.getJobStats()).thenReturn(Map.of(
                "totalJobs", 3,
                "jobStats", List.of()
        ));

        mockMvc.perform(get("/api/jobs/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalJobs").value(3));
    }

    // ─── GET /api/jobs/{jobName}/counts ──────────────────────────────────────

    @Test
    @DisplayName("GET /api/jobs/{jobName}/counts should return success and failure counts")
    void getCountsShouldReturnCounts() throws Exception {
        when(jobAuditService.countSuccesses("counted-job")).thenReturn(5L);
        when(jobAuditService.countFailures("counted-job")).thenReturn(2L);

        mockMvc.perform(get("/api/jobs/counted-job/counts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.successes").value(5))
                .andExpect(jsonPath("$.failures").value(2));
    }

    // ─── DELETE /api/jobs/{jobName} ───────────────────────────────────────────

    @Test
    @DisplayName("DELETE /api/jobs/{jobName} should delete and return 204")
    void deleteByJobNameShouldReturn204() throws Exception {
        doNothing().when(jobAuditService).deleteByJobName("del-job");

        mockMvc.perform(delete("/api/jobs/del-job"))
                .andExpect(status().isNoContent());

        verify(jobAuditService).deleteByJobName("del-job");
    }

    // ─── DELETE /api/jobs ─────────────────────────────────────────────────────

    @Test
    @DisplayName("DELETE /api/jobs should delete all logs and return 204")
    void deleteAllShouldReturn204() throws Exception {
        doNothing().when(jobAuditService).deleteAll();

        mockMvc.perform(delete("/api/jobs"))
                .andExpect(status().isNoContent());

        verify(jobAuditService).deleteAll();
    }

    // ─── GET /api/jobs/range ──────────────────────────────────────────────────

    @Test
    @DisplayName("GET /api/jobs/range should return logs within date window")
    void getByDateRangeShouldReturn200() throws Exception {
        when(jobAuditService.findByDateRange(any(), any()))
                .thenReturn(List.of(buildLog("range-job", Status.SUCCESS)));

        mockMvc.perform(get("/api/jobs/range")
                        .param("from", "2024-01-01T00:00:00")
                        .param("to", "2024-12-31T23:59:59"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].jobName").value("range-job"));
    }
}
