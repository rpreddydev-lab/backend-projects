package com.designpatterns.template;

import org.springframework.stereotype.Component;

@Component("pdfReport")
public class PdfReportGenerator extends ReportGenerator {
    @Override protected String getFormat() { return "PDF"; }
    @Override protected String fetchData(String name)     { return "DATA[" + name + "]"; }
    @Override protected String processData(String raw)    { return "PROCESSED:" + raw.trim(); }
    @Override protected String formatOutput(String name, String data) {
        return "<<PDF>> Report: %s\n%s".formatted(name, data);
    }
}
