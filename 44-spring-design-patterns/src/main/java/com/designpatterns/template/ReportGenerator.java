package com.designpatterns.template;

import lombok.extern.slf4j.Slf4j;

/**
 * Template Method pattern — defines skeleton of report generation algorithm.
 * Subclasses override specific steps.
 */
@Slf4j
public abstract class ReportGenerator {

    /** Template method — the skeleton */
    public final String generate(String reportName) {
        StringBuilder sb = new StringBuilder();
        sb.append(fetchData(reportName)).append("\n");
        sb.append(processData(sb.toString())).append("\n");
        sb.append(formatOutput(reportName, sb.toString()));
        log.info("[{}] Report generated: {}", getFormat(), reportName);
        return sb.toString();
    }

    protected abstract String fetchData(String reportName);
    protected abstract String processData(String rawData);
    protected abstract String formatOutput(String reportName, String data);
    protected abstract String getFormat();
}
