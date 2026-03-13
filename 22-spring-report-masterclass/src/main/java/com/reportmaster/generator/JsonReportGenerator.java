package com.reportmaster.generator;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.reportmaster.domain.ReportFormat;
import com.reportmaster.domain.ReportJob;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class JsonReportGenerator implements ReportGenerator {

    private static final Logger log = LoggerFactory.getLogger(JsonReportGenerator.class);
    private final ObjectMapper objectMapper;

    public JsonReportGenerator(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper.copy()
                .enable(SerializationFeature.INDENT_OUTPUT);
    }

    @Override
    public byte[] generate(ReportDataContext ctx, ReportJob job) {
        log.debug("Generating JSON for job {} with {} rows", job.getId(), ctx.getRows().size());

        List<String> headers = ctx.getHeaders();
        List<Map<String, Object>> records = new ArrayList<>(ctx.getRows().size());

        for (List<Object> row : ctx.getRows()) {
            Map<String, Object> record = new LinkedHashMap<>();
            for (int i = 0; i < headers.size(); i++) {
                record.put(headers.get(i), i < row.size() ? row.get(i) : null);
            }
            records.add(record);
        }

        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("title",       ctx.getTitle());
        envelope.put("reportType",  ctx.getReportType());
        envelope.put("totalRows",   ctx.getTotalRows());
        envelope.put("columns",     headers);
        envelope.put("data",        records);

        try {
            return objectMapper.writeValueAsBytes(envelope);
        } catch (IOException e) {
            throw new RuntimeException("JSON generation failed for job " + job.getId(), e);
        }
    }

    @Override public ReportFormat supportedFormat() { return ReportFormat.JSON; }
    @Override public String contentType()           { return "application/json; charset=UTF-8"; }
    @Override public String fileExtension()         { return "json"; }
}
