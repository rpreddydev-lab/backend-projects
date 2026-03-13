package com.reportmaster.generator;

import com.itextpdf.io.font.constants.StandardFonts;
import com.itextpdf.kernel.colors.ColorConstants;
import com.itextpdf.kernel.colors.DeviceRgb;
import com.itextpdf.kernel.events.Event;
import com.itextpdf.kernel.events.IEventHandler;
import com.itextpdf.kernel.events.PdfDocumentEvent;
import com.itextpdf.kernel.font.PdfFont;
import com.itextpdf.kernel.font.PdfFontFactory;
import com.itextpdf.kernel.geom.PageSize;
import com.itextpdf.kernel.geom.Rectangle;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfPage;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.kernel.pdf.canvas.PdfCanvas;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.element.Cell;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.itextpdf.layout.properties.TextAlignment;
import com.itextpdf.layout.properties.UnitValue;
import com.reportmaster.config.ReportProperties;
import com.reportmaster.domain.ReportFormat;
import com.reportmaster.domain.ReportJob;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Component
public class PdfReportGenerator implements ReportGenerator {

    private static final Logger log = LoggerFactory.getLogger(PdfReportGenerator.class);

    private static final DeviceRgb HEADER_COLOR   = new DeviceRgb(0x1F, 0x49, 0x7D);
    private static final DeviceRgb ALT_ROW_COLOR  = new DeviceRgb(0xF2, 0xF2, 0xF2);
    private static final DeviceRgb BORDER_COLOR   = new DeviceRgb(0xCC, 0xCC, 0xCC);
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final ReportProperties props;

    public PdfReportGenerator(ReportProperties props) {
        this.props = props;
    }

    @Override
    public byte[] generate(ReportDataContext ctx, ReportJob job) {
        log.debug("Generating PDF for job {} with {} rows", job.getId(), ctx.getRows().size());

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            PdfWriter writer = new PdfWriter(baos);
            PdfDocument pdfDoc = new PdfDocument(writer);

            // Use landscape for wide reports
            boolean landscape = ctx.getColumnCount() > 6;
            PageSize pageSize = landscape ? PageSize.A4.rotate() : PageSize.A4;
            pdfDoc.setDefaultPageSize(pageSize);

            // Register header/footer event handler
            pdfDoc.addEventHandler(PdfDocumentEvent.END_PAGE,
                    new HeaderFooterHandler(ctx.getTitle(), props.getCompanyName()));

            // Watermark
            if (props.isPdfWatermark()) {
                pdfDoc.addEventHandler(PdfDocumentEvent.END_PAGE,
                        new WatermarkHandler(props.getPdfWatermarkText()));
            }

            Document doc = new Document(pdfDoc, pageSize);
            doc.setMargins(70, 36, 50, 36); // top margin leaves room for header

            // Title
            PdfFont boldFont = PdfFontFactory.createFont(StandardFonts.HELVETICA_BOLD);
            doc.add(new Paragraph(ctx.getTitle())
                    .setFont(boldFont)
                    .setFontSize(16)
                    .setFontColor(HEADER_COLOR)
                    .setMarginBottom(4));

            // Subtitle
            PdfFont regularFont = PdfFontFactory.createFont(StandardFonts.HELVETICA);
            doc.add(new Paragraph("Generated: " + LocalDateTime.now().format(FORMATTER) +
                    "   |   Rows: " + ctx.getTotalRows())
                    .setFont(regularFont)
                    .setFontSize(9)
                    .setFontColor(ColorConstants.GRAY)
                    .setMarginBottom(12));

            // Data table
            int cols = ctx.getHeaders().size();
            float[] colWidths = new float[cols];
            for (int i = 0; i < cols; i++) colWidths[i] = 1f;

            Table table = new Table(UnitValue.createPercentArray(colWidths)).useAllAvailableWidth();

            // Header cells
            for (String header : ctx.getHeaders()) {
                Cell cell = new Cell()
                        .add(new Paragraph(header).setFont(boldFont).setFontSize(9))
                        .setBackgroundColor(HEADER_COLOR)
                        .setFontColor(ColorConstants.WHITE)
                        .setPadding(5);
                table.addHeaderCell(cell);
            }

            // Data cells with alternating rows
            int rowIndex = 0;
            for (List<Object> dataRow : ctx.getRows()) {
                boolean isAlt = rowIndex % 2 == 1;
                for (Object val : dataRow) {
                    String text = val == null ? "" : val.toString();
                    Cell cell = new Cell()
                            .add(new Paragraph(text).setFont(regularFont).setFontSize(8))
                            .setPadding(4);
                    if (isAlt) {
                        cell.setBackgroundColor(ALT_ROW_COLOR);
                    }
                    table.addCell(cell);
                }
                rowIndex++;
            }

            doc.add(table);
            doc.close();

            return baos.toByteArray();

        } catch (IOException e) {
            throw new RuntimeException("PDF generation failed for job " + job.getId(), e);
        }
    }

    // ── Page Header / Footer handler ───────────────────────────────────────
    private static class HeaderFooterHandler implements IEventHandler {
        private final String title;
        private final String company;

        HeaderFooterHandler(String title, String company) {
            this.title = title;
            this.company = company;
        }

        @Override
        public void handleEvent(Event event) {
            PdfDocumentEvent docEvent = (PdfDocumentEvent) event;
            PdfDocument pdfDoc = docEvent.getDocument();
            PdfPage page = docEvent.getPage();
            Rectangle pageSize = page.getPageSize();
            PdfCanvas canvas = new PdfCanvas(page.newContentStreamBefore(), page.getResources(), pdfDoc);

            try {
                PdfFont font = PdfFontFactory.createFont(StandardFonts.HELVETICA);
                PdfFont boldFont = PdfFontFactory.createFont(StandardFonts.HELVETICA_BOLD);

                // Header line
                float headerY = pageSize.getTop() - 30;
                canvas.saveState()
                        .setStrokeColor(new DeviceRgb(0x1F, 0x49, 0x7D))
                        .setLineWidth(1.5f)
                        .moveTo(36, headerY - 5)
                        .lineTo(pageSize.getWidth() - 36, headerY - 5)
                        .stroke()
                        .restoreState();

                canvas.beginText()
                        .setFontAndSize(boldFont, 10)
                        .setColor(new DeviceRgb(0x1F, 0x49, 0x7D), true)
                        .moveText(36, headerY)
                        .showText(company)
                        .endText();

                canvas.beginText()
                        .setFontAndSize(font, 9)
                        .setColor(ColorConstants.DARK_GRAY, true)
                        .moveText(pageSize.getWidth() / 2 - 50, headerY)
                        .showText(title)
                        .endText();

                // Footer
                int pageNum = pdfDoc.getPageNumber(page);
                int totalPages = pdfDoc.getNumberOfPages();
                String footerText = "Page " + pageNum + " of " + totalPages;

                canvas.beginText()
                        .setFontAndSize(font, 8)
                        .setColor(ColorConstants.GRAY, true)
                        .moveText(pageSize.getWidth() / 2 - 20, 20)
                        .showText(footerText)
                        .endText();

                canvas.release();
            } catch (IOException e) {
                throw new RuntimeException("PDF header/footer rendering failed", e);
            }
        }
    }

    // ── Watermark handler ──────────────────────────────────────────────────
    private static class WatermarkHandler implements IEventHandler {
        private final String text;

        WatermarkHandler(String text) {
            this.text = text;
        }

        @Override
        public void handleEvent(Event event) {
            PdfDocumentEvent docEvent = (PdfDocumentEvent) event;
            PdfDocument pdfDoc = docEvent.getDocument();
            PdfPage page = docEvent.getPage();
            Rectangle pageSize = page.getPageSize();
            PdfCanvas canvas = new PdfCanvas(page.newContentStreamBefore(), page.getResources(), pdfDoc);

            try {
                PdfFont font = PdfFontFactory.createFont(StandardFonts.HELVETICA_BOLD);
                canvas.saveState()
                        .setExtGState(new com.itextpdf.kernel.pdf.extgstate.PdfExtGState().setFillOpacity(0.08f))
                        .beginText()
                        .setFontAndSize(font, 80)
                        .setColor(ColorConstants.LIGHT_GRAY, true)
                        .setTextMatrix(
                                (float) Math.cos(Math.toRadians(45)),
                                (float) Math.sin(Math.toRadians(45)),
                                -(float) Math.sin(Math.toRadians(45)),
                                (float) Math.cos(Math.toRadians(45)),
                                pageSize.getWidth() / 4,
                                pageSize.getHeight() / 4)
                        .showText(text)
                        .endText()
                        .restoreState()
                        .release();
            } catch (IOException e) {
                throw new RuntimeException("Watermark rendering failed", e);
            }
        }
    }

    @Override public ReportFormat supportedFormat() { return ReportFormat.PDF; }
    @Override public String contentType()           { return "application/pdf"; }
    @Override public String fileExtension()         { return "pdf"; }
}
