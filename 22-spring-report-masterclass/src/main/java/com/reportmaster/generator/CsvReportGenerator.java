package com.reportmaster.generator;

import com.opencsv.CSVWriter;
import com.reportmaster.domain.ReportFormat;
import com.reportmaster.domain.ReportJob;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Component
public class CsvReportGenerator implements ReportGenerator {

    private static final Logger log = LoggerFactory.getLogger(CsvReportGenerator.class);

    // UTF-8 BOM — makes Excel open the file correctly on Windows
    private static final byte[] BOM = new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};

    @Override
    public byte[] generate(ReportDataContext ctx, ReportJob job) {
        log.debug("Generating CSV for job {} with {} rows", job.getId(), ctx.getRows().size());

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            baos.write(BOM);
            try (CSVWriter writer = new CSVWriter(
                    new OutputStreamWriter(baos, StandardCharsets.UTF_8),
                    CSVWriter.DEFAULT_SEPARATOR,
                    CSVWriter.DEFAULT_QUOTE_CHARACTER,
                    CSVWriter.DEFAULT_ESCAPE_CHARACTER,
                    CSVWriter.DEFAULT_LINE_END)) {

                // Header row
                writer.writeNext(ctx.getHeaders().toArray(String[]::new));

                // Data rows
                for (List<Object> row : ctx.getRows()) {
                    String[] line = row.stream()
                            .map(v -> v == null ? "" : v.toString())
                            .toArray(String[]::new);
                    writer.writeNext(line);
                }
            }
            return baos.toByteArray();
        } catch (IOException e) {
            throw new RuntimeException("CSV generation failed for job " + job.getId(), e);
        }
    }

    @Override public ReportFormat supportedFormat() { return ReportFormat.CSV; }
    @Override public String contentType()           { return "text/csv; charset=UTF-8"; }
    @Override public String fileExtension()         { return "csv"; }
}
