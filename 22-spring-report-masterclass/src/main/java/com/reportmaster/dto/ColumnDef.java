package com.reportmaster.dto;

/**
 * Defines one column in a generated report.
 */
public record ColumnDef(
        /** Source field name / JSON key */
        String name,

        /** Display header in the report */
        String header,

        /** DATA_TYPE hint: STRING, NUMBER, DATE, BOOLEAN, CURRENCY */
        String dataType,

        /** Column width in characters (Excel) or points (PDF) */
        int width,

        /** Java format pattern for dates/numbers (e.g., "yyyy-MM-dd", "#,##0.00") */
        String format,

        /** Include this column in totals/summary row */
        boolean summable
) {
    public ColumnDef(String name, String header) {
        this(name, header, "STRING", 20, null, false);
    }

    public ColumnDef(String name, String header, String dataType, boolean summable) {
        this(name, header, dataType, 20, null, summable);
    }
}
