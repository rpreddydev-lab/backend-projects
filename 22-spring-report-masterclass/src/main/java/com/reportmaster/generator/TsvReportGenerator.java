package com.reportmaster.generator;

import com.reportmaster.domain.ReportFormat;
import com.reportmaster.domain.ReportJob;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Component
public class TsvReportGenerator implements ReportGenerator {

    private static final Logger log = LoggerFactory.getLogger(TsvReportGenerator.class);

    @Override
    public byte[] generate(ReportDataContext ctx, ReportJob job) {
        log.debug("Generating TSV for job {} with {} rows", job.getId(), ctx.getRows().size());

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
             Writer writer = new OutputStreamWriter(baos, StandardCharsets.UTF_8)) {

            // Header row
            writer.write(String.join("\t", ctx.getHeaders()));
            writer.write("\r\n");

            // Data rows
            for (List<Object> row : ctx.getRows()) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < row.size(); i++) {
                    if (i > 0) sb.append('\t');
                    Object val = row.get(i);
                    if (val != null) {
                        // Escape tabs and newlines inside values
                        sb.append(val.toString()
                                .replace("\t", " ")
                                .replace("\r\n", " ")
                                .replace("\n", " "));
                    }
                }
                writer.write(sb.toString());
                writer.write("\r\n");
            }
            writer.flush();
            return baos.toByteArray();

        } catch (IOException e) {
            throw new RuntimeException("TSV generation failed for job " + job.getId(), e);
        }
    }

    @Override public ReportFormat supportedFormat() { return ReportFormat.TSV; }
    @Override public String contentType()           { return "text/tab-separated-values; charset=UTF-8"; }
    @Override public String fileExtension()         { return "tsv"; }
}
