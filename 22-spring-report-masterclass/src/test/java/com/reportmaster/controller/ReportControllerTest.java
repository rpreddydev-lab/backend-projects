package com.reportmaster.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.reportmaster.domain.ReportFormat;
import com.reportmaster.domain.ReportStatus;
import com.reportmaster.domain.ReportType;
import com.reportmaster.dto.ReportJobDto;
import com.reportmaster.dto.ReportRequest;
import com.reportmaster.dto.ReportStatsDto;
import com.reportmaster.generator.ReportGenerator;
import com.reportmaster.generator.ReportGeneratorFactory;
import com.reportmaster.service.ReportService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ReportController.class)
class ReportControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;

    @MockBean ReportService reportService;
    @MockBean ReportGeneratorFactory factory;

    private ReportJobDto completedJob() {
        return new ReportJobDto(
                "test-job-id-1234", ReportType.EMPLOYEE, ReportFormat.CSV,
                ReportStatus.COMPLETED, "Employee Report", "user1",
                35L, 2048L, "/tmp/report.csv", null, 250L,
                Instant.now().minusSeconds(1), Instant.now(),
                Instant.now().plusSeconds(86400),
                Instant.now().minusSeconds(2), Instant.now()
        );
    }

    private ReportJobDto queuedJob() {
        return new ReportJobDto(
                "async-job-id-5678", ReportType.SALES, ReportFormat.EXCEL,
                ReportStatus.QUEUED, "Sales Report", "manager",
                null, null, null, null, null,
                null, null, null, Instant.now(), Instant.now()
        );
    }

    @Test
    void postReport_syncReturns201() throws Exception {
        ReportRequest req = new ReportRequest(
                ReportType.EMPLOYEE, ReportFormat.CSV,
                "Employee Report", "user1",
                null, null, null, false, null);

        when(reportService.generate(any())).thenReturn(completedJob());

        mockMvc.perform(post("/api/reports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.format").value("CSV"));
    }

    @Test
    void postReport_asyncReturns202() throws Exception {
        ReportRequest req = new ReportRequest(
                ReportType.SALES, ReportFormat.EXCEL,
                "Sales Report", "manager",
                null, null, null, true, null);

        when(reportService.generate(any())).thenReturn(queuedJob());

        mockMvc.perform(post("/api/reports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("QUEUED"));
    }

    @Test
    void getJob_returns200() throws Exception {
        when(reportService.getJob("test-job-id-1234")).thenReturn(completedJob());

        mockMvc.perform(get("/api/reports/test-job-id-1234"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("test-job-id-1234"))
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    void listJobs_returns200() throws Exception {
        when(reportService.listJobs(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(completedJob())));

        mockMvc.perform(get("/api/reports"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content[0].id").value("test-job-id-1234"));
    }

    @Test
    void download_returnsCsvContentType() throws Exception {
        when(reportService.getJob("test-job-id-1234")).thenReturn(completedJob());
        when(reportService.download("test-job-id-1234"))
                .thenReturn(new ByteArrayResource("id,name\r\n1,Alice\r\n".getBytes()));

        ReportGenerator gen = org.mockito.Mockito.mock(ReportGenerator.class);
        when(gen.contentType()).thenReturn("text/csv");
        when(gen.fileExtension()).thenReturn("csv");
        when(factory.getGenerator(ReportFormat.CSV)).thenReturn(gen);

        mockMvc.perform(get("/api/reports/test-job-id-1234/download"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", org.hamcrest.Matchers.containsString("text/csv")))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("attachment")));
    }

    @Test
    void cancel_returns200() throws Exception {
        ReportJobDto cancelled = new ReportJobDto(
                "job-to-cancel", ReportType.ORDERS, ReportFormat.PDF,
                ReportStatus.CANCELLED, "Order Report", "user2",
                null, null, null, null, null,
                null, null, null, Instant.now(), Instant.now());

        when(reportService.cancel("job-to-cancel")).thenReturn(cancelled);

        mockMvc.perform(post("/api/reports/job-to-cancel/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    void getStats_returns200() throws Exception {
        ReportStatsDto stats = new ReportStatsDto(
                100L, 15L, 3L, 1L, 2L,
                Map.of("COMPLETED", 80L, "FAILED", 20L),
                Map.of("CSV", 40L, "EXCEL", 60L),
                Map.of("EMPLOYEE", 50L, "SALES", 50L),
                350.0);

        when(reportService.getStats()).thenReturn(stats);

        mockMvc.perform(get("/api/reports/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalJobs").value(100))
                .andExpect(jsonPath("$.avgDurationMs").value(350.0));
    }

    @Test
    void postReport_missingReportType_returns400() throws Exception {
        String badBody = """
                {"format":"CSV","title":"Test"}
                """;

        mockMvc.perform(post("/api/reports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badBody))
                .andExpect(status().isBadRequest());
    }
}
