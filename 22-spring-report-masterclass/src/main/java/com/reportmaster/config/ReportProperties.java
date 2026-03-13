package com.reportmaster.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties(prefix = "app.report")
@Validated
public class ReportProperties {

    /** Directory to store generated report files */
    @NotNull
    private String storageDir = System.getProperty("java.io.tmpdir") + "/reports";

    /** How many hours before a completed report expires and is deleted */
    @Min(1)
    private int retentionHours = 24;

    /** Max rows allowed per synchronous report (larger → async) */
    @Min(1)
    private int maxSyncRows = 10_000;

    /** Max rows allowed per report overall */
    @Min(1)
    private int maxRows = 1_000_000;

    /** Async thread pool size */
    @Min(1)
    private int asyncPoolSize = 5;

    /** Streaming batch size for large datasets */
    @Min(100)
    private int streamingBatchSize = 5_000;

    /** Company/title to embed in PDF headers */
    private String companyName = "ReportMaster";

    /** Logo path (classpath or filesystem) for PDF header */
    private String logoPath;

    /** Enable watermark on PDF reports */
    private boolean pdfWatermark = false;

    private String pdfWatermarkText = "CONFIDENTIAL";

    /** Whether to include summary/totals row in Excel */
    private boolean excelSummaryRow = true;

    /** Whether to freeze the header row in Excel */
    private boolean excelFreezeHeader = true;

    // Getters & Setters

    public String getStorageDir() { return storageDir; }
    public void setStorageDir(String storageDir) { this.storageDir = storageDir; }

    public int getRetentionHours() { return retentionHours; }
    public void setRetentionHours(int retentionHours) { this.retentionHours = retentionHours; }

    public int getMaxSyncRows() { return maxSyncRows; }
    public void setMaxSyncRows(int maxSyncRows) { this.maxSyncRows = maxSyncRows; }

    public int getMaxRows() { return maxRows; }
    public void setMaxRows(int maxRows) { this.maxRows = maxRows; }

    public int getAsyncPoolSize() { return asyncPoolSize; }
    public void setAsyncPoolSize(int asyncPoolSize) { this.asyncPoolSize = asyncPoolSize; }

    public int getStreamingBatchSize() { return streamingBatchSize; }
    public void setStreamingBatchSize(int streamingBatchSize) { this.streamingBatchSize = streamingBatchSize; }

    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }

    public String getLogoPath() { return logoPath; }
    public void setLogoPath(String logoPath) { this.logoPath = logoPath; }

    public boolean isPdfWatermark() { return pdfWatermark; }
    public void setPdfWatermark(boolean pdfWatermark) { this.pdfWatermark = pdfWatermark; }

    public String getPdfWatermarkText() { return pdfWatermarkText; }
    public void setPdfWatermarkText(String pdfWatermarkText) { this.pdfWatermarkText = pdfWatermarkText; }

    public boolean isExcelSummaryRow() { return excelSummaryRow; }
    public void setExcelSummaryRow(boolean excelSummaryRow) { this.excelSummaryRow = excelSummaryRow; }

    public boolean isExcelFreezeHeader() { return excelFreezeHeader; }
    public void setExcelFreezeHeader(boolean excelFreezeHeader) { this.excelFreezeHeader = excelFreezeHeader; }
}
