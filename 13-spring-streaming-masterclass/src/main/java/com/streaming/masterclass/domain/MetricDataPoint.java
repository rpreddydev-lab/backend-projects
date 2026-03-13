package com.streaming.masterclass.domain;

import java.time.Instant;

/**
 * A single metric data point streamed via SSE.
 * Demonstrates: Live server metrics pushed to browser clients.
 */
public class MetricDataPoint {

    private String metricName;
    private double value;
    private String unit;
    private String host;
    private Instant timestamp;

    public MetricDataPoint() {}

    public MetricDataPoint(String metricName, double value, String unit) {
        this.metricName = metricName;
        this.value = value;
        this.unit = unit;
        this.host = "localhost";
        this.timestamp = Instant.now();
    }

    // Getters & Setters
    public String getMetricName() { return metricName; }
    public void setMetricName(String metricName) { this.metricName = metricName; }

    public double getValue() { return value; }
    public void setValue(double value) { this.value = value; }

    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }

    public String getHost() { return host; }
    public void setHost(String host) { this.host = host; }

    public Instant getTimestamp() { return timestamp; }
    public void setTimestamp(Instant timestamp) { this.timestamp = timestamp; }
}
