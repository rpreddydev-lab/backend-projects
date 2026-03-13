package com.reportmaster.generator;

import com.reportmaster.domain.ReportFormat;
import com.reportmaster.domain.ReportJob;
import com.reportmaster.domain.ReportStatus;
import com.reportmaster.domain.ReportType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CsvReportGeneratorTest {

    private CsvReportGenerator generator;
    private ReportDataContext ctx;
    private ReportJob job;

    @BeforeEach
    void setUp() {
        generator = new CsvReportGenerator();

        ctx = ReportDataContext.builder()
                .title("Employee Report")
                .reportType("EMPLOYEE")
                .headers(List.of("ID", "First Name", "Last Name", "Email"))
                .rows(List.of(
                        List.of(1L, "Alice", "Johnson", "alice@acme.com"),
                        List.of(2L, "Bob", "Williams", "bob@acme.com"),
                        List.of(3L, "Carol", "Brown", "carol,comma@acme.com") // test quoting
                ))
                .build();

        job = new ReportJob();
        job.setReportType(ReportType.EMPLOYEE);
        job.setFormat(ReportFormat.CSV);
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
    void generate_startWithUtf8Bom() {
        byte[] bytes = generator.generate(ctx, job);
        // UTF-8 BOM: EF BB BF
        assertThat(bytes[0]).isEqualTo((byte) 0xEF);
        assertThat(bytes[1]).isEqualTo((byte) 0xBB);
        assertThat(bytes[2]).isEqualTo((byte) 0xBF);
    }

    @Test
    void generate_containsHeaderRow() {
        byte[] bytes = generator.generate(ctx, job);
        String content = new String(bytes, StandardCharsets.UTF_8).stripLeading(); // skip BOM
        assertThat(content).contains("ID");
        assertThat(content).contains("First Name");
        assertThat(content).contains("Email");
    }

    @Test
    void generate_containsAllDataRows() {
        byte[] bytes = generator.generate(ctx, job);
        String content = new String(bytes, StandardCharsets.UTF_8);
        assertThat(content).contains("Alice");
        assertThat(content).contains("Bob");
        assertThat(content).contains("Carol");
    }

    @Test
    void generate_correctRowCount() {
        byte[] bytes = generator.generate(ctx, job);
        String content = new String(bytes, StandardCharsets.UTF_8);
        // 1 header + 3 data rows = 4 lines (may have trailing newline)
        long lines = content.lines().filter(l -> !l.isBlank()).count();
        assertThat(lines).isEqualTo(4);
    }

    @Test
    void generate_quotesValueWithComma() {
        byte[] bytes = generator.generate(ctx, job);
        String content = new String(bytes, StandardCharsets.UTF_8);
        assertThat(content).contains("\"carol,comma@acme.com\"");
    }

    @Test
    void supportedFormat_isCsv() {
        assertThat(generator.supportedFormat()).isEqualTo(ReportFormat.CSV);
    }

    @Test
    void contentType_isCsv() {
        assertThat(generator.contentType()).contains("text/csv");
    }

    @Test
    void fileExtension_isCsv() {
        assertThat(generator.fileExtension()).isEqualTo("csv");
    }
}
