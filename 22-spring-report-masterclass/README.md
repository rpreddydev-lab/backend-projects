# 22 — Spring Report Masterclass

## What Is This Project?

A **comprehensive Spring Boot report generation reference** that covers generating
CSV, Excel (XLSX), PDF, JSON, and TSV reports from database data using the
**Strategy pattern** — each format is a pluggable `ReportGenerator` bean.
Large reports auto-promote to async execution; small reports deliver inline.

---

## Why Does It Exist?

| Problem | Solution |
|---|---|
| "I need to export data as CSV, Excel, and PDF from the same endpoint" | `ReportGeneratorFactory` maps each `ReportFormat` to its generator bean; controller accepts `?format=CSV\|EXCEL\|PDF` |
| "Generating 100k-row Excel files crashes my app with OOM" | `SXSSFWorkbook(rowAccessWindow=100)` — streaming POI writes rows to disk, only last N rows in memory |
| "PDF reports need page headers, footers, and a CONFIDENTIAL watermark" | iText7 `PdfDocumentEvent.END_PAGE` handler draws header/footer/watermark on every page |
| "Report generation blocks the HTTP thread for minutes" | `AsyncReportService.executeAsync()` — `@Async` thread pool; controller returns 202 with `jobId`, poll for status |
| "Very large reports (>10k rows) should run async automatically" | `ReportService` checks `ctx.getRows().size() > props.getMaxSyncRows()` — auto-promotes to async |
| "I need to track report history and download previous reports" | `ReportJob` JPA entity — stores status, row count, file size, duration, storage path, expiry |

---

## How Is It Implemented?

```
POST /api/reports/generate?format=EXCEL
│
▼
┌───────────────────────────────────────────┐
│  ReportController                         │
│  POST /generate → sync or 202 async      │
│  GET  /{jobId}  → job status             │
│  GET  /{jobId}/download → file bytes     │
└──────────────────┬────────────────────────┘
                   │
                   ▼
┌───────────────────────────────────────────┐
│  ReportService                            │
│  1. Create ReportJob (QUEUED/PROCESSING) │
│  2. DataFetchService.fetch()             │
│  3. If rows > maxSyncRows → async        │
│  4. factory.getGenerator(format)        │
│  5. generator.generate(ctx, job)        │
│  6. storage.store(jobId, ext, bytes)    │
│  7. Update job COMPLETED / FAILED       │
└──────────────────┬────────────────────────┘
                   │
     ┌─────────────┼──────────────┐
     ▼             ▼              ▼
┌──────────┐ ┌──────────┐ ┌──────────────┐
│ CSV      │ │ Excel    │ │ PDF          │
│ opencsv  │ │ SXSSFWb  │ │ iText7       │
│ UTF-8 BOM│ │ streaming│ │ header+footer│
└──────────┘ └──────────┘ └──────────────┘
     ▼             ▼              ▼
     └─────────────┴──────────────┘
                   │
       ┌───────────┘
       ▼
ReportStorageService (local filesystem)
```

---

## Table of Contents

1. [Technology Stack](#technology-stack)
2. [Project Structure](#project-structure)
3. [Core Concepts](#core-concepts)
   - [ReportGenerator Strategy Pattern](#1-reportgenerator-strategy-pattern)
   - [ReportGeneratorFactory](#2-reportgeneratorfactory)
   - [CSV Generator — opencsv + UTF-8 BOM](#3-csv-generator--opencsv--utf-8-bom)
   - [Excel Generator — SXSSFWorkbook Streaming](#4-excel-generator--sxssfworkbook-streaming)
   - [PDF Generator — iText7](#5-pdf-generator--itext7)
   - [Sync vs Async Report Execution](#6-sync-vs-async-report-execution)
   - [ReportJob Audit Entity](#7-reportjob-audit-entity)
   - [Scheduled Cleanup](#8-scheduled-cleanup)
4. [REST API Reference](#rest-api-reference)
5. [Running the Application](#running-the-application)
6. [Configuration Reference](#configuration-reference)
7. [Key Learning Points](#key-learning-points)

---

## Technology Stack

| Dependency | Purpose |
|---|---|
| `poi-ooxml` (Apache POI) | `SXSSFWorkbook` — streaming XLSX generation |
| `itext-core` (iText 7) | PDF page layout, tables, fonts, event handlers |
| `opencsv` | `CSVWriter` — CSV with quoting and escaping |
| `spring-retry` + `spring-aspects` | `@Retryable` on data fetch failures |
| `spring-boot-starter-data-jpa` | `ReportJob` audit persistence |
| H2 / PostgreSQL | In-memory (dev) / PostgreSQL (prod) |
| Micrometer + Prometheus | Report metrics |

---

## Project Structure

```
22-spring-report-masterclass/
└── src/main/java/com/reportmaster/
    ├── config/
    │   ├── AppConfig.java              # @EnableAsync, @EnableScheduling, @EnableRetry
    │   └── ReportProperties.java       # @ConfigurationProperties app.report.*
    ├── controller/
    │   └── ReportController.java       # POST /generate, GET /{id}, GET /{id}/download
    ├── domain/
    │   ├── ReportJob.java              # JPA entity: status, format, rowCount, path, expiry
    │   ├── ReportFormat.java           # Enum: CSV, EXCEL, PDF, JSON, TSV
    │   ├── ReportStatus.java           # Enum: QUEUED, PROCESSING, COMPLETED, FAILED
    │   └── ReportType.java             # Enum: SALES, EMPLOYEE, ORDER, CUSTOM
    ├── generator/
    │   ├── ReportGenerator.java        # Strategy interface: generate(), format, contentType
    │   ├── ReportGeneratorFactory.java # EnumMap registry; getGenerator(format)
    │   ├── ReportDataContext.java      # Title, headers, rows, totalRows
    │   ├── CsvReportGenerator.java     # opencsv + UTF-8 BOM
    │   ├── ExcelReportGenerator.java   # Apache POI SXSSFWorkbook
    │   ├── PdfReportGenerator.java     # iText7: tables, fonts, event handlers
    │   ├── JsonReportGenerator.java    # Jackson ObjectMapper
    │   └── TsvReportGenerator.java     # Tab-separated
    ├── service/
    │   ├── ReportService.java          # Orchestrator: sync/async decision, job lifecycle
    │   ├── DataFetchService.java       # Fetch + transform data → ReportDataContext
    │   ├── AsyncReportService.java     # @Async("reportExecutor")
    │   ├── ReportStorageService.java   # Write/read bytes from local disk
    │   └── ScheduledReportService.java # @Scheduled cleanup of expired jobs
    └── repository/
        └── ReportJobRepository.java
```

---

## Core Concepts

### 1. ReportGenerator Strategy Pattern

```java
public interface ReportGenerator {
    byte[] generate(ReportDataContext ctx, ReportJob job);
    ReportFormat supportedFormat();  // CSV | EXCEL | PDF | JSON | TSV
    String contentType();            // "text/csv" | "application/vnd.openxmlformats..."
    String fileExtension();          // "csv" | "xlsx" | "pdf"
}
```

Every generator is a `@Component` — Spring collects all implementations.

---

### 2. ReportGeneratorFactory

Injects all `ReportGenerator` beans via constructor injection (Spring collects
`List<ReportGenerator>`) and builds an `EnumMap`:

```java
@Component
public class ReportGeneratorFactory {
    private final Map<ReportFormat, ReportGenerator> registry = new EnumMap<>(ReportFormat.class);

    public ReportGeneratorFactory(List<ReportGenerator> generators) {
        for (ReportGenerator g : generators) {
            registry.put(g.supportedFormat(), g);
        }
    }

    public ReportGenerator getGenerator(ReportFormat format) {
        ReportGenerator gen = registry.get(format);
        if (gen == null) throw new IllegalArgumentException("No generator for: " + format);
        return gen;
    }
}
```

Usage in `ReportService`:
```java
ReportGenerator gen = factory.getGenerator(job.getFormat());   // e.g. ExcelReportGenerator
byte[] bytes = gen.generate(ctx, job);                         // polymorphic dispatch
storage.store(job.getId(), gen.fileExtension(), bytes);
```

---

### 3. CSV Generator — opencsv + UTF-8 BOM

```java
@Component
public class CsvReportGenerator implements ReportGenerator {

    // UTF-8 BOM: tells Excel to open as UTF-8 on Windows
    private static final byte[] BOM = new byte[]{(byte)0xEF, (byte)0xBB, (byte)0xBF};

    @Override
    public byte[] generate(ReportDataContext ctx, ReportJob job) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            baos.write(BOM);  // must be first — before the CSVWriter

            try (CSVWriter writer = new CSVWriter(
                    new OutputStreamWriter(baos, StandardCharsets.UTF_8))) {
                // Header row
                writer.writeNext(ctx.getHeaders().toArray(String[]::new));

                // Data rows — null → empty string
                for (List<Object> row : ctx.getRows()) {
                    String[] line = row.stream()
                        .map(v -> v == null ? "" : v.toString())
                        .toArray(String[]::new);
                    writer.writeNext(line);
                }
            }
            return baos.toByteArray();
        }
    }

    @Override public ReportFormat supportedFormat() { return ReportFormat.CSV; }
    @Override public String contentType()           { return "text/csv; charset=UTF-8"; }
    @Override public String fileExtension()         { return "csv"; }
}
```

**Key notes:**
- The UTF-8 BOM (`EF BB BF`) must be written before the `CSVWriter` — the `CSVWriter` then writes UTF-8 encoded text following it
- `CSVWriter` handles quoting of fields that contain commas, quotes, or newlines automatically

---

### 4. Excel Generator — SXSSFWorkbook Streaming

For reports with more than 1,000 rows, `SXSSFWorkbook` (Streaming User Model) is
used. It writes rows to a temp file when they exceed the row access window,
preventing `OutOfMemoryError`:

```java
boolean streaming = ctx.getRows().size() > 1_000;
SXSSFWorkbook wb = streaming
    ? new SXSSFWorkbook(100)    // keep only last 100 rows in memory
    : new SXSSFWorkbook(-1);    // keep all rows in memory (small reports)

wb.setCompressTempFiles(true);  // gzip the temp file on disk

SXSSFSheet sheet = wb.createSheet(truncate(ctx.getTitle(), 31));
if (!streaming) {
    sheet.trackAllColumnsForAutoSizing();  // auto-size not available in streaming mode
}
```

**Styling with `CellStyle`:**
```java
// Header style: bold white text on #1F497D background
CellStyle headerStyle = wb.createCellStyle();
Font font = wb.createFont();
font.setBold(true);
font.setColor(IndexedColors.WHITE.getIndex());
headerStyle.setFont(font);
headerStyle.setFillForegroundColor(new XSSFColor(new byte[]{0x1F, 0x49, 0x7D}));
headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
```

**Freeze header rows:**
```java
if (props.isExcelFreezeHeader()) {
    sheet.createFreezePane(0, 2);  // freeze rows 0 and 1 (title + header)
}
```

**Summary row:**
```java
if (props.isExcelSummaryRow()) {
    Row sumRow = sheet.createRow(rowIdx);
    // Add SUM formula for numeric columns
    for (int c = 0; c < headers.size(); c++) {
        Cell cell = sumRow.createCell(c);
        cell.setCellFormula("SUM(" + columnLetter(c) + "3:" + columnLetter(c) + rowIdx + ")");
    }
}
```

---

### 5. PDF Generator — iText7

```java
@Override
public byte[] generate(ReportDataContext ctx, ReportJob job) {
    try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
        PdfWriter writer = new PdfWriter(baos);
        PdfDocument pdfDoc = new PdfDocument(writer);

        // Landscape for wide reports
        boolean landscape = ctx.getColumnCount() > 6;
        PageSize pageSize = landscape ? PageSize.A4.rotate() : PageSize.A4;
        pdfDoc.setDefaultPageSize(pageSize);

        // Header/footer on every page
        pdfDoc.addEventHandler(PdfDocumentEvent.END_PAGE,
            new HeaderFooterHandler(ctx.getTitle(), props.getCompanyName()));

        // Optional watermark
        if (props.isPdfWatermark()) {
            pdfDoc.addEventHandler(PdfDocumentEvent.END_PAGE,
                new WatermarkHandler(props.getPdfWatermarkText()));
        }

        Document doc = new Document(pdfDoc, pageSize);
        doc.setMargins(70, 36, 50, 36);  // top margin leaves room for header

        // Title
        PdfFont boldFont = PdfFontFactory.createFont(StandardFonts.HELVETICA_BOLD);
        doc.add(new Paragraph(ctx.getTitle())
            .setFont(boldFont).setFontSize(16)
            .setFontColor(new DeviceRgb(0x1F, 0x49, 0x7D)));

        // Data table
        Table table = new Table(UnitValue.createPercentArray(colWidths))
            .useAllAvailableWidth();

        // Alternating row colors
        for (int r = 0; r < rows.size(); r++) {
            boolean alt = r % 2 == 1;
            for (Object val : rows.get(r)) {
                Cell cell = new Cell().add(new Paragraph(val != null ? val.toString() : ""));
                if (alt) cell.setBackgroundColor(new DeviceRgb(0xF2, 0xF2, 0xF2));
                table.addCell(cell);
            }
        }
        doc.add(table);
        doc.close();
        return baos.toByteArray();
    }
}
```

**Page header/footer event handler:**
```java
private static class HeaderFooterHandler implements IEventHandler {
    @Override
    public void handleEvent(Event event) {
        PdfDocumentEvent docEvent = (PdfDocumentEvent) event;
        PdfPage page = docEvent.getPage();
        PdfCanvas canvas = new PdfCanvas(page);
        Rectangle pageSize = page.getPageSize();

        // Draw header line
        canvas.setStrokeColor(HEADER_COLOR)
              .setLineWidth(1.5f)
              .moveTo(36, pageSize.getTop() - 55)
              .lineTo(pageSize.getRight() - 36, pageSize.getTop() - 55)
              .stroke();

        // Page number footer
        new Canvas(canvas, pageSize)
            .add(new Paragraph("Page " + docEvent.getDocument().getPageNumber(page))
                .setTextAlignment(TextAlignment.RIGHT)
                .setFontSize(8)
                .setFixedPosition(36, 20, pageSize.getWidth() - 72));
    }
}
```

**Watermark handler:**
```java
private static class WatermarkHandler implements IEventHandler {
    @Override
    public void handleEvent(Event event) {
        PdfCanvas canvas = new PdfCanvas(page);
        canvas.saveState()
              .setFillColorRgb(0.8f, 0.8f, 0.8f)    // light gray
              .concatMatrix(1, 0.5, -0.5, 1, 0, 0)   // rotate 30°
              .beginText()
              .setFontAndSize(font, 80)
              .moveText(100, 200)
              .showText(watermarkText)                // e.g. "CONFIDENTIAL"
              .endText()
              .restoreState();
    }
}
```

---

### 6. Sync vs Async Report Execution

```java
@Transactional
public ReportJobDto generate(ReportRequest request) {
    ReportJob job = buildJob(request);
    jobRepo.save(job);

    if (request.async()) {
        asyncService.executeAsync(job, request);  // fire and forget
        return ReportJobDto.from(job);            // return immediately (QUEUED)
    }

    // Sync path
    ReportDataContext ctx = dataFetch.fetch(job, request);

    // Auto-promote to async if too many rows
    if (ctx.getRows().size() > props.getMaxSyncRows()) {  // default: 10,000
        job.setStatus(ReportStatus.QUEUED);
        jobRepo.save(job);
        asyncService.executeAsync(job, request);
        return ReportJobDto.from(job);
    }

    // Small enough — run inline
    ReportGenerator gen = factory.getGenerator(job.getFormat());
    byte[] bytes = gen.generate(ctx, job);
    storage.store(job.getId(), gen.fileExtension(), bytes);
    job.setStatus(ReportStatus.COMPLETED);
    jobRepo.save(job);
    return ReportJobDto.from(job);
}
```

`AsyncReportService`:
```java
@Service
public class AsyncReportService {

    @Async("reportExecutor")
    public void executeAsync(ReportJob job, ReportRequest request) {
        // Same generation logic, runs in a dedicated thread pool
        job.setStatus(ReportStatus.PROCESSING);
        jobRepo.save(job);

        ReportDataContext ctx = dataFetch.fetch(job, request);
        ReportGenerator gen = factory.getGenerator(job.getFormat());
        byte[] bytes = gen.generate(ctx, job);
        storage.store(job.getId(), gen.fileExtension(), bytes);

        job.setStatus(ReportStatus.COMPLETED);
        jobRepo.save(job);
    }
}
```

---

### 7. ReportJob Audit Entity

```java
@Entity
@Table(name = "report_jobs")
public class ReportJob {
    @Id private String id;                               // UUID
    @Enumerated(EnumType.STRING) private ReportStatus status;  // QUEUED → PROCESSING → COMPLETED
    @Enumerated(EnumType.STRING) private ReportFormat format;  // CSV, EXCEL, PDF
    @Enumerated(EnumType.STRING) private ReportType reportType; // SALES, EMPLOYEE, ORDER
    private String title;
    private Long rowCount;
    private Long fileSizeBytes;
    private Long durationMs;
    private String storagePath;    // path to the generated file
    private Instant expiresAt;     // for cleanup
    private Instant startedAt;
    private Instant completedAt;
    private String errorMessage;
}
```

---

### 8. Scheduled Cleanup

```java
@Scheduled(fixedRate = 60_000)  // every minute
public void cleanupExpiredReports() {
    List<ReportJob> expired = jobRepo.findByExpiresAtBefore(Instant.now());
    for (ReportJob job : expired) {
        storage.delete(job.getId());  // delete file bytes
        jobRepo.delete(job);           // delete metadata record
    }
}
```

Retention is configurable via `app.report.retention-hours` (default: 24 hours).

---

## REST API Reference

**Base URL:** `http://localhost:8080`

| Method | Path | Description |
|---|---|---|
| `POST` | `/api/reports/generate` | Generate a report (sync or async) |
| `GET` | `/api/reports/{jobId}` | Poll job status |
| `GET` | `/api/reports/{jobId}/download` | Download the completed report file |
| `GET` | `/api/reports` | List all report jobs (paginated) |
| `GET` | `/api/reports/stats` | Report counts by status/format |
| `DELETE` | `/api/reports/{jobId}` | Delete a report job and its file |

### Generate Report Request

```json
POST /api/reports/generate
{
  "reportType": "SALES",
  "format": "EXCEL",
  "async": false,
  "dateFrom": "2024-01-01",
  "dateTo": "2024-12-31",
  "filters": { "region": "US", "minAmount": 1000 }
}
```

### Example Requests

```bash
# Generate CSV report (sync)
curl -X POST http://localhost:8080/api/reports/generate \
  -H "Content-Type: application/json" \
  -d '{"reportType":"SALES","format":"CSV","async":false}'

# Generate large Excel report (async — auto-promoted if >10k rows)
curl -X POST http://localhost:8080/api/reports/generate \
  -H "Content-Type: application/json" \
  -d '{"reportType":"EMPLOYEE","format":"EXCEL","async":true}'
# Returns: {"jobId":"abc-uuid","status":"QUEUED"}

# Poll for completion
curl http://localhost:8080/api/reports/abc-uuid
# Returns: {"status":"COMPLETED","rowCount":50000,"durationMs":3241}

# Download the file
curl http://localhost:8080/api/reports/abc-uuid/download -o report.xlsx

# Generate PDF with watermark
curl -X POST http://localhost:8080/api/reports/generate \
  -H "Content-Type: application/json" \
  -d '{"reportType":"ORDER","format":"PDF","async":false}'
```

---

## Running the Application

```bash
cd 22-spring-report-masterclass
./mvnw spring-boot:run
```

- **Port:** 8080
- **H2 Console:** http://localhost:8080/h2-console (JDBC: `jdbc:h2:mem:reportdb`)
- **Reports stored:** `$TMPDIR/reportmaster/`

---

## Configuration Reference

```yaml
app:
  report:
    storage-dir: /tmp/reportmaster     # where generated report files are stored
    retention-hours: 24                # auto-delete after N hours
    max-sync-rows: 10000               # above this → auto-promote to async
    max-rows: 1000000                  # hard limit per report
    async-pool-size: 5                 # thread pool for @Async report jobs
    streaming-batch-size: 5000         # rows fetched per JPA page

    # Excel options
    excel-summary-row: true            # add SUM formula row at the bottom
    excel-freeze-header: true          # freeze title + header rows

    # PDF options
    company-name: ReportMaster         # printed in page header
    pdf-watermark: false               # enable diagonal watermark
    pdf-watermark-text: CONFIDENTIAL   # watermark text
```

---

## Key Learning Points

| Concept | File | Key Insight |
|---|---|---|
| Strategy + Factory | `ReportGeneratorFactory.java` | Inject `List<ReportGenerator>` — Spring auto-discovers all implementations; `EnumMap` provides O(1) lookup by format |
| SXSSFWorkbook streaming | `ExcelReportGenerator.java` | `new SXSSFWorkbook(100)` keeps only 100 rows in memory; critical for 100k+ row exports |
| Auto-size columns | `ExcelReportGenerator.java` | `trackAllColumnsForAutoSizing()` only works with non-streaming mode — skip it for large datasets |
| UTF-8 BOM in CSV | `CsvReportGenerator.java` | Write BOM bytes `EF BB BF` before the CSVWriter — makes Excel open correctly on Windows |
| iText7 event handlers | `PdfReportGenerator.java` | `PdfDocumentEvent.END_PAGE` fires after each page renders — draw headers/footers/watermarks here |
| Landscape PDF | `PdfReportGenerator.java` | `PageSize.A4.rotate()` when column count > 6 — fits more data per page |
| Sync auto-promote | `ReportService.java` | Fetch data first, then decide — if rows exceed threshold, switch to async without re-fetching |
| `@Async` thread pool | `AsyncReportService.java` | Dedicated `reportExecutor` thread pool prevents report jobs from starving HTTP threads |
| Job audit + expiry | `ReportJob.java` | `expiresAt = Instant.now() + retentionHours` — `@Scheduled` cleanup queries `expiresAt < now()` |
| `ByteArrayOutputStream` | All generators | All generators buffer into a `ByteArrayOutputStream` — allows exact `Content-Length` in HTTP response |
