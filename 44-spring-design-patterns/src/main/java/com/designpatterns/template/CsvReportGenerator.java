package com.designpatterns.template;

import org.springframework.stereotype.Component;

@Component("csvReport")
public class CsvReportGenerator extends ReportGenerator {
    @Override protected String getFormat() { return "CSV"; }
    @Override protected String fetchData(String name)     { return "id,name,value\n1," + name + ",100"; }
    @Override protected String processData(String raw)    { return raw.replace(",", ";"); }
    @Override protected String formatOutput(String name, String data) {
        return "# CSV Report: %s\n%s".formatted(name, data);
    }
}
