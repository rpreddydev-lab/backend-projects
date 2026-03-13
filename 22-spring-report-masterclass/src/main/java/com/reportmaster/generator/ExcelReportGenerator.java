package com.reportmaster.generator;

import com.reportmaster.config.ReportProperties;
import com.reportmaster.domain.ReportFormat;
import com.reportmaster.domain.ReportJob;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.streaming.SXSSFSheet;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;

@Component
public class ExcelReportGenerator implements ReportGenerator {

    private static final Logger log = LoggerFactory.getLogger(ExcelReportGenerator.class);

    private static final int STREAMING_THRESHOLD = 1_000; // use SXSSFWorkbook above this
    private static final int ROW_ACCESS_WINDOW   = 100;

    private static final byte[] HEADER_BG = new byte[]{(byte) 0x1F, (byte) 0x49, (byte) 0x7D}; // #1F497D
    private static final byte[] ALT_ROW   = new byte[]{(byte) 0xF2, (byte) 0xF2, (byte) 0xF2}; // #F2F2F2

    private final ReportProperties props;

    public ExcelReportGenerator(ReportProperties props) {
        this.props = props;
    }

    @Override
    public byte[] generate(ReportDataContext ctx, ReportJob job) {
        log.debug("Generating Excel for job {} with {} rows", job.getId(), ctx.getRows().size());

        boolean streaming = ctx.getRows().size() > STREAMING_THRESHOLD;
        SXSSFWorkbook wb = streaming
                ? new SXSSFWorkbook(ROW_ACCESS_WINDOW)
                : new SXSSFWorkbook(-1); // keep all rows in memory

        wb.setCompressTempFiles(true);

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            SXSSFSheet sheet = wb.createSheet(truncate(ctx.getTitle(), 31));
            if (!streaming) {
                sheet.trackAllColumnsForAutoSizing();
            }

            // ── Styles ──────────────────────────────────────────────
            CellStyle headerStyle = createHeaderStyle(wb);
            CellStyle altRowStyle = createAltRowStyle(wb);
            CellStyle dateStyle   = createDateStyle(wb);
            CellStyle numStyle    = createNumberStyle(wb);

            // ── Title row ───────────────────────────────────────────
            int rowIdx = 0;
            Row titleRow = sheet.createRow(rowIdx++);
            Cell titleCell = titleRow.createCell(0);
            titleCell.setCellValue(ctx.getTitle());
            CellStyle titleStyle = wb.createCellStyle();
            Font tf = wb.createFont();
            tf.setBold(true);
            tf.setFontHeightInPoints((short) 14);
            titleStyle.setFont(tf);
            titleCell.setCellStyle(titleStyle);
            if (!ctx.getHeaders().isEmpty()) {
                sheet.addMergedRegion(new CellRangeAddress(0, 0, 0, ctx.getHeaders().size() - 1));
            }

            // ── Header row ──────────────────────────────────────────
            Row headerRow = sheet.createRow(rowIdx++);
            List<String> headers = ctx.getHeaders();
            for (int c = 0; c < headers.size(); c++) {
                Cell cell = headerRow.createCell(c);
                cell.setCellValue(headers.get(c));
                cell.setCellStyle(headerStyle);
            }

            if (props.isExcelFreezeHeader()) {
                sheet.createFreezePane(0, 2); // freeze rows 0 and 1
            }

            // ── Data rows ───────────────────────────────────────────
            for (List<Object> dataRow : ctx.getRows()) {
                Row row = sheet.createRow(rowIdx);
                boolean alternate = rowIdx % 2 == 0;
                for (int c = 0; c < dataRow.size(); c++) {
                    Cell cell = row.createCell(c);
                    Object val = dataRow.get(c);
                    setCellValue(cell, val, alternate ? altRowStyle : null, dateStyle, numStyle);
                }
                rowIdx++;
            }

            // ── Summary / totals row ────────────────────────────────
            if (props.isExcelSummaryRow() && !ctx.getRows().isEmpty()) {
                Row sumRow = sheet.createRow(rowIdx);
                Cell label = sumRow.createCell(0);
                label.setCellValue("Total rows: " + ctx.getRows().size());
                CellStyle boldStyle = wb.createCellStyle();
                Font bf = wb.createFont();
                bf.setBold(true);
                boldStyle.setFont(bf);
                label.setCellStyle(boldStyle);
            }

            // ── Auto-size columns (only for non-streaming) ──────────
            if (!streaming) {
                for (int c = 0; c < headers.size(); c++) {
                    sheet.autoSizeColumn(c);
                }
            } else {
                for (int c = 0; c < headers.size(); c++) {
                    sheet.setColumnWidth(c, 20 * 256);
                }
            }

            // ── Auto-filter ─────────────────────────────────────────
            if (!headers.isEmpty() && ctx.getRows().size() > 0) {
                sheet.setAutoFilter(new CellRangeAddress(1, 1, 0, headers.size() - 1));
            }

            wb.write(baos);
            return baos.toByteArray();

        } catch (IOException e) {
            throw new RuntimeException("Excel generation failed for job " + job.getId(), e);
        } finally {
            wb.dispose();
            try { wb.close(); } catch (IOException ignored) {}
        }
    }

    // ── Helper: assign value and style ──────────────────────────────────────
    private void setCellValue(Cell cell, Object val,
                              CellStyle altStyle, CellStyle dateStyle, CellStyle numStyle) {
        if (val == null) {
            cell.setBlank();
            if (altStyle != null) cell.setCellStyle(altStyle);
            return;
        }
        if (val instanceof Number num) {
            cell.setCellValue(num.doubleValue());
            cell.setCellStyle(val instanceof BigDecimal || val instanceof Float || val instanceof Double
                    ? numStyle : (altStyle != null ? altStyle : numStyle));
        } else if (val instanceof LocalDate ld) {
            cell.setCellValue(ld.toString());
            cell.setCellStyle(altStyle != null ? altStyle : dateStyle);
        } else if (val instanceof LocalDateTime ldt) {
            cell.setCellValue(ldt.toString());
            cell.setCellStyle(altStyle != null ? altStyle : dateStyle);
        } else if (val instanceof Date d) {
            cell.setCellValue(d);
            cell.setCellStyle(dateStyle);
        } else if (val instanceof Boolean b) {
            cell.setCellValue(b);
            if (altStyle != null) cell.setCellStyle(altStyle);
        } else {
            cell.setCellValue(val.toString());
            if (altStyle != null) cell.setCellStyle(altStyle);
        }
    }

    // ── Style factories ─────────────────────────────────────────────────────
    private CellStyle createHeaderStyle(Workbook wb) {
        CellStyle style = wb.createCellStyle();
        Font font = wb.createFont();
        font.setBold(true);
        font.setColor(IndexedColors.WHITE.getIndex());
        font.setFontHeightInPoints((short) 11);
        style.setFont(font);

        if (wb instanceof SXSSFWorkbook sxssf) {
            XSSFColor color = new XSSFColor(HEADER_BG, null);
            style.setFillForegroundColor(color.getIndex());
        }
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
        style.setWrapText(false);
        return style;
    }

    private CellStyle createAltRowStyle(Workbook wb) {
        CellStyle style = wb.createCellStyle();
        if (wb instanceof SXSSFWorkbook) {
            XSSFColor color = new XSSFColor(ALT_ROW, null);
            style.setFillForegroundColor(color.getIndex());
        }
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        return style;
    }

    private CellStyle createDateStyle(Workbook wb) {
        CellStyle style = wb.createCellStyle();
        CreationHelper ch = wb.getCreationHelper();
        style.setDataFormat(ch.createDataFormat().getFormat("yyyy-mm-dd"));
        return style;
    }

    private CellStyle createNumberStyle(Workbook wb) {
        CellStyle style = wb.createCellStyle();
        CreationHelper ch = wb.getCreationHelper();
        style.setDataFormat(ch.createDataFormat().getFormat("#,##0.00"));
        return style;
    }

    private String truncate(String s, int max) {
        if (s == null) return "Sheet1";
        return s.length() <= max ? s : s.substring(0, max);
    }

    @Override public ReportFormat supportedFormat() { return ReportFormat.EXCEL; }
    @Override public String contentType()           { return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"; }
    @Override public String fileExtension()         { return "xlsx"; }
}
