package com.reportmaster.generator;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.reportmaster.domain.ReportFormat;
import com.reportmaster.domain.ReportJob;
import com.reportmaster.domain.ReportStatus;
import com.reportmaster.domain.ReportType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class JsonReportGeneratorTest {

    private JsonReportGenerator generator;
    private ReportDataContext ctx;
    private ReportJob job;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        generator = new JsonReportGenerator(new ObjectMapper());

        ctx = ReportDataContext.builder()
                .title("Employee Report")
                .reportType("EMPLOYEE")
                .headers(List.of("id", "firstName", "department", "salary"))
                .rows(List.of(
                        List.of(1L, "Alice", "Engineering", 115000.00),
                        List.of(2L, "Bob", "Product", 120000.00),
                        List.of(3L, "Carol", "Design", 88000.00)
                ))
                .totalRows(3L)
                .build();

        job = new ReportJob();
        job.setReportType(ReportType.EMPLOYEE);
        job.setFormat(ReportFormat.JSON);
        job.setTitle("Employee Report");
        job.setRequestedBy("test");
        job.setStatus(ReportStatus.RUNNING);
    }

    @Test
    void generate_returnsNonEmptyBytes() {
        byte[] bytes = generator.generate(ctx, job);
        assertThat(bytes).isNotEmpty();
    }

    @Test
    void generate_producesValidJson() throws Exception {
        byte[] bytes = generator.generate(ctx, job);
        JsonNode root = objectMapper.readTree(bytes);
        assertThat(root).isNotNull();
        assertThat(root.isObject()).isTrue();
    }

    @Test
    void generate_hasEnvelopeFields() throws Exception {
        byte[] bytes = generator.generate(ctx, job);
        JsonNode root = objectMapper.readTree(bytes);
        assertThat(root.has("title")).isTrue();
        assertThat(root.has("reportType")).isTrue();
        assertThat(root.has("totalRows")).isTrue();
        assertThat(root.has("columns")).isTrue();
        assertThat(root.has("data")).isTrue();
    }

    @Test
    void generate_dataIsArray() throws Exception {
        byte[] bytes = generator.generate(ctx, job);
        JsonNode root = objectMapper.readTree(bytes);
        assertThat(root.get("data").isArray()).isTrue();
        assertThat(root.get("data").size()).isEqualTo(3);
    }

    @Test
    void generate_rowsHaveCorrectKeys() throws Exception {
        byte[] bytes = generator.generate(ctx, job);
        JsonNode root = objectMapper.readTree(bytes);
        JsonNode firstRow = root.get("data").get(0);
        assertThat(firstRow.has("id")).isTrue();
        assertThat(firstRow.has("firstName")).isTrue();
        assertThat(firstRow.has("department")).isTrue();
        assertThat(firstRow.has("salary")).isTrue();
    }

    @Test
    void generate_rowValuesAreCorrect() throws Exception {
        byte[] bytes = generator.generate(ctx, job);
        JsonNode root = objectMapper.readTree(bytes);
        JsonNode firstRow = root.get("data").get(0);
        assertThat(firstRow.get("firstName").asText()).isEqualTo("Alice");
        assertThat(firstRow.get("department").asText()).isEqualTo("Engineering");
    }

    @Test
    void generate_totalRowsMatchesData() throws Exception {
        byte[] bytes = generator.generate(ctx, job);
        JsonNode root = objectMapper.readTree(bytes);
        assertThat(root.get("totalRows").asLong()).isEqualTo(3L);
    }

    @Test
    void supportedFormat_isJson() {
        assertThat(generator.supportedFormat()).isEqualTo(ReportFormat.JSON);
    }

    @Test
    void fileExtension_isJson() {
        assertThat(generator.fileExtension()).isEqualTo("json");
    }
}
