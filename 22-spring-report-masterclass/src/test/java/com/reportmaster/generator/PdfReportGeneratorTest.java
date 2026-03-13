package com.reportmaster.generator;

import com.reportmaster.config.ReportProperties;
import com.reportmaster.domain.ReportFormat;
import com.reportmaster.domain.ReportJob;
import com.reportmaster.domain.ReportStatus;
import com.reportmaster.domain.ReportType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PdfReportGeneratorTest {

    private PdfReportGenerator generator;
    private ReportDataContext ctx;
    private ReportJob job;

    @BeforeEach
    void setUp() {
        ReportProperties props = new ReportProperties();
        props.setCompanyName("TestCo");
        props.setPdfWatermark(true);
        props.setPdfWatermarkText("DRAFT");

        generator = new PdfReportGenerator(props);

        ctx = ReportDataContext.builder()
                .title("Order Report")
                .reportType("ORDERS")
                .headers(List.of("Order#", "Customer", "Total", "Status"))
                .rows(List.of(
                        List.of("ORD-001", "Acme Corp", "24500.00", "DELIVERED"),
                        List.of("ORD-002", "TechStart", "38000.00", "DELIVERED")
                ))
                .build();

        job = new ReportJob();
        job.setReportType(ReportType.ORDERS);
        job.setFormat(ReportFormat.PDF);
        job.setTitle("Order Report");
        job.setRequestedBy("test");
        job.setStatus(ReportStatus.RUNNING);
    }

    @Test
    void generate_returnsNonEmptyBytes() {
        byte[] bytes = generator.generate(ctx, job);
        assertThat(bytes).isNotEmpty();
    }

    @Test
    void generate_startWithPdfMagicBytes() {
        byte[] bytes = generator.generate(ctx, job);
        // PDF magic: %PDF
        assertThat((char) bytes[0]).isEqualTo('%');
        assertThat((char) bytes[1]).isEqualTo('P');
        assertThat((char) bytes[2]).isEqualTo('D');
        assertThat((char) bytes[3]).isEqualTo('F');
    }

    @Test
    void generate_minimalSizeCheck() {
        byte[] bytes = generator.generate(ctx, job);
        assertThat(bytes.length).isGreaterThan(1024); // any real PDF is >1KB
    }

    @Test
    void generate_endWithPdfEof() {
        byte[] bytes = generator.generate(ctx, job);
        String tail = new String(bytes, bytes.length - 10, 10);
        assertThat(tail).contains("%%EOF");
    }

    @Test
    void generate_emptyDataContextProducesValidPdf() {
        ReportDataContext empty = ReportDataContext.builder()
                .title("Empty").reportType("TEST")
                .headers(List.of("Col A", "Col B"))
                .rows(List.of())
                .build();

        byte[] bytes = generator.generate(empty, job);
        assertThat(bytes).isNotEmpty();
        assertThat((char) bytes[0]).isEqualTo('%');
    }

    @Test
    void supportedFormat_isPdf() {
        assertThat(generator.supportedFormat()).isEqualTo(ReportFormat.PDF);
    }

    @Test
    void fileExtension_isPdf() {
        assertThat(generator.fileExtension()).isEqualTo("pdf");
    }
}
