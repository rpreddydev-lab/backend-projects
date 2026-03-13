package com.reportmaster.generator;

import com.reportmaster.config.ReportProperties;
import com.reportmaster.domain.ReportFormat;
import com.reportmaster.domain.ReportJob;
import com.reportmaster.domain.ReportStatus;
import com.reportmaster.domain.ReportType;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ExcelReportGeneratorTest {

    private ExcelReportGenerator generator;
    private ReportDataContext ctx;
    private ReportJob job;

    @BeforeEach
    void setUp() {
        ReportProperties props = new ReportProperties();
        props.setExcelFreezeHeader(true);
        props.setExcelSummaryRow(true);
        props.setCompanyName("TestCo");

        generator = new ExcelReportGenerator(props);

        ctx = ReportDataContext.builder()
                .title("Sales Report")
                .reportType("SALES")
                .headers(List.of("ID", "Product", "Amount", "Sale Date"))
                .rows(List.of(
                        List.of(1L, "Cloud Pro", new BigDecimal("24500.00"), "2024-01-15"),
                        List.of(2L, "Analytics Suite", new BigDecimal("38000.00"), "2024-01-22"),
                        List.of(3L, "IoT Gateway", new BigDecimal("12750.00"), "2024-02-03")
                ))
                .build();

        job = new ReportJob();
        job.setReportType(ReportType.SALES);
        job.setFormat(ReportFormat.EXCEL);
        job.setTitle("Sales Report");
        job.setRequestedBy("test");
        job.setStatus(ReportStatus.RUNNING);
    }

    @Test
    void generate_returnsNonEmptyBytes() {
        byte[] bytes = generator.generate(ctx, job);
        assertThat(bytes).isNotEmpty();
    }

    @Test
    void generate_isValidXlsx() throws IOException {
        byte[] bytes = generator.generate(ctx, job);
        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            assertThat(wb.getNumberOfSheets()).isGreaterThan(0);
        }
    }

    @Test
    void generate_sheetHasCorrectName() throws IOException {
        byte[] bytes = generator.generate(ctx, job);
        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            Sheet sheet = wb.getSheetAt(0);
            assertThat(sheet.getSheetName()).isEqualTo("Sales Report");
        }
    }

    @Test
    void generate_headerRowIsBold() throws IOException {
        byte[] bytes = generator.generate(ctx, job);
        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            Sheet sheet = wb.getSheetAt(0);
            // Row 0 = title row, Row 1 = header row
            Row headerRow = sheet.getRow(1);
            assertThat(headerRow).isNotNull();
            Cell firstCell = headerRow.getCell(0);
            assertThat(firstCell).isNotNull();
            CellStyle style = firstCell.getCellStyle();
            Font font = wb.getFontAt(style.getFontIndex());
            assertThat(font.getBold()).isTrue();
        }
    }

    @Test
    void generate_containsExpectedDataRows() throws IOException {
        byte[] bytes = generator.generate(ctx, job);
        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            Sheet sheet = wb.getSheetAt(0);
            // Row 0 = title, Row 1 = header, Row 2+ = data
            assertThat(sheet.getPhysicalNumberOfRows()).isGreaterThanOrEqualTo(5); // title + header + 3 data
        }
    }

    @Test
    void generate_firstDataCellHasCorrectValue() throws IOException {
        byte[] bytes = generator.generate(ctx, job);
        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            Sheet sheet = wb.getSheetAt(0);
            Row dataRow = sheet.getRow(2); // first data row
            assertThat(dataRow).isNotNull();
            Cell cell = dataRow.getCell(1); // "Product" column
            assertThat(cell).isNotNull();
            assertThat(cell.getStringCellValue()).isEqualTo("Cloud Pro");
        }
    }

    @Test
    void supportedFormat_isExcel() {
        assertThat(generator.supportedFormat()).isEqualTo(ReportFormat.EXCEL);
    }

    @Test
    void fileExtension_isXlsx() {
        assertThat(generator.fileExtension()).isEqualTo("xlsx");
    }
}
