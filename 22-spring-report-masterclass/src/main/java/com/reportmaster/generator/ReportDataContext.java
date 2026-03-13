package com.reportmaster.generator;

import java.util.List;
import java.util.Map;

/**
 * Immutable data container passed to every report generator.
 * Generators are pure functions: given this context, they produce bytes.
 */
public class ReportDataContext {

    private final String title;
    private final String reportType;
    private final List<String> headers;
    private final List<List<Object>> rows;
    private final Map<String, Object> metadata;
    private final long totalRows;

    private ReportDataContext(Builder b) {
        this.title = b.title;
        this.reportType = b.reportType;
        this.headers = List.copyOf(b.headers);
        this.rows = List.copyOf(b.rows);
        this.metadata = b.metadata == null ? Map.of() : Map.copyOf(b.metadata);
        this.totalRows = b.totalRows > 0 ? b.totalRows : b.rows.size();
    }

    public String getTitle()                   { return title; }
    public String getReportType()              { return reportType; }
    public List<String> getHeaders()           { return headers; }
    public List<List<Object>> getRows()        { return rows; }
    public Map<String, Object> getMetadata()   { return metadata; }
    public long getTotalRows()                 { return totalRows; }
    public int getColumnCount()                { return headers.size(); }

    // ---------------------------------------------------------------
    public static Builder builder() { return new Builder(); }

    public static class Builder {
        private String title = "Report";
        private String reportType = "CUSTOM";
        private List<String> headers = List.of();
        private List<List<Object>> rows = List.of();
        private Map<String, Object> metadata;
        private long totalRows;

        public Builder title(String title)                             { this.title = title; return this; }
        public Builder reportType(String reportType)                   { this.reportType = reportType; return this; }
        public Builder headers(List<String> headers)                   { this.headers = headers; return this; }
        public Builder rows(List<List<Object>> rows)                   { this.rows = rows; return this; }
        public Builder metadata(Map<String, Object> metadata)          { this.metadata = metadata; return this; }
        public Builder totalRows(long totalRows)                       { this.totalRows = totalRows; return this; }
        public ReportDataContext build()                               { return new ReportDataContext(this); }
    }
}
