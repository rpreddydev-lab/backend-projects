package com.reportmaster.generator;

import com.reportmaster.domain.ReportFormat;
import com.reportmaster.domain.ReportJob;

/**
 * Strategy interface for report file generation.
 * Every implementation is a Spring-managed bean.
 */
public interface ReportGenerator {

    /**
     * Generate the report and return its bytes.
     *
     * @param ctx  the data to render
     * @param job  the job metadata (for headers, watermarks, etc.)
     * @return raw file bytes
     */
    byte[] generate(ReportDataContext ctx, ReportJob job);

    ReportFormat supportedFormat();

    /** MIME content type (e.g. "text/csv") */
    String contentType();

    /** File extension without leading dot (e.g. "csv") */
    String fileExtension();
}
