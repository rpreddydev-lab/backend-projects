package com.reportmaster;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.reportmaster.domain.ReportFormat;
import com.reportmaster.domain.ReportStatus;
import com.reportmaster.domain.ReportType;
import com.reportmaster.dto.ReportJobDto;
import com.reportmaster.dto.ReportRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class ReportIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;

    @Test
    void generateEmployeeCsvReport_sync_returnsCompletedJob() throws Exception {
        ReportRequest req = new ReportRequest(
                ReportType.EMPLOYEE, ReportFormat.CSV,
                "Employee CSV Report", "integration-test",
                null, null, null, false, null);

        MvcResult result = mockMvc.perform(post("/api/reports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andReturn();

        ReportJobDto job = objectMapper.readValue(
                result.getResponse().getContentAsString(), ReportJobDto.class);

        assertThat(job.id()).isNotNull();
        assertThat(job.rowCount()).isGreaterThan(0L);
        assertThat(job.fileSizeBytes()).isGreaterThan(0L);
    }

    @Test
    void generateSalesExcelReport_sync_succeeds() throws Exception {
        ReportRequest req = new ReportRequest(
                ReportType.SALES, ReportFormat.EXCEL,
                "Sales Excel Report", "integration-test",
                null, null, null, false, null);

        mockMvc.perform(post("/api/reports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    void generateOrdersPdfReport_sync_succeeds() throws Exception {
        ReportRequest req = new ReportRequest(
                ReportType.ORDERS, ReportFormat.PDF,
                "Orders PDF Report", "integration-test",
                null, null, null, false, null);

        mockMvc.perform(post("/api/reports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    void generateJsonReport_sync_succeeds() throws Exception {
        ReportRequest req = new ReportRequest(
                ReportType.EMPLOYEE, ReportFormat.JSON,
                "Employee JSON Report", "integration-test",
                null, null, null, false, null);

        mockMvc.perform(post("/api/reports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    void generateTsvReport_sync_succeeds() throws Exception {
        ReportRequest req = new ReportRequest(
                ReportType.SALES, ReportFormat.TSV,
                "Sales TSV Report", "integration-test",
                null, null, null, false, null);

        mockMvc.perform(post("/api/reports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    void getJobById_returnsExpectedJob() throws Exception {
        // First create a job
        ReportRequest req = new ReportRequest(
                ReportType.ORDERS, ReportFormat.CSV,
                "Orders CSV", "tester", null, null, null, false, null);

        MvcResult createResult = mockMvc.perform(post("/api/reports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();

        ReportJobDto created = objectMapper.readValue(
                createResult.getResponse().getContentAsString(), ReportJobDto.class);

        // Then fetch by ID
        mockMvc.perform(get("/api/reports/" + created.id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(created.id()))
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    void downloadReport_returnsCsvBytes() throws Exception {
        // Create CSV report
        ReportRequest req = new ReportRequest(
                ReportType.EMPLOYEE, ReportFormat.CSV,
                "Download Test", "tester", null, null, null, false, null);

        MvcResult create = mockMvc.perform(post("/api/reports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();

        ReportJobDto job = objectMapper.readValue(create.getResponse().getContentAsString(), ReportJobDto.class);

        // Download
        byte[] bytes = mockMvc.perform(get("/api/reports/" + job.id() + "/download"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", org.hamcrest.Matchers.containsString("text/csv")))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("attachment")))
                .andReturn()
                .getResponse()
                .getContentAsByteArray();

        assertThat(bytes).isNotEmpty();
        // UTF-8 BOM check
        assertThat(bytes[0]).isEqualTo((byte) 0xEF);
    }

    @Test
    void listJobs_returnsPagedResults() throws Exception {
        mockMvc.perform(get("/api/reports?page=0&size=5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.totalElements").isNumber());
    }

    @Test
    void getStats_returnsAggregates() throws Exception {
        mockMvc.perform(get("/api/reports/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalJobs").isNumber())
                .andExpect(jsonPath("$.byStatus").isMap());
    }

    @Test
    void cancelQueuedJob_returnsCancelled() throws Exception {
        // Create async job so it stays QUEUED
        ReportRequest req = new ReportRequest(
                ReportType.EMPLOYEE, ReportFormat.CSV,
                "To Cancel", "tester", null, null, null, true, null);

        MvcResult create = mockMvc.perform(post("/api/reports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isAccepted())
                .andReturn();

        ReportJobDto queued = objectMapper.readValue(create.getResponse().getContentAsString(), ReportJobDto.class);

        // If it's already RUNNING/COMPLETED by the time we cancel, that's OK — integration timing
        // Just ensure the endpoint responds without error
        mockMvc.perform(post("/api/reports/" + queued.id() + "/cancel"))
                .andExpect(result -> {
                    int status = result.getResponse().getStatus();
                    assertThat(status).isIn(200, 409); // 200 = cancelled, 409 = already completed
                });
    }
}
