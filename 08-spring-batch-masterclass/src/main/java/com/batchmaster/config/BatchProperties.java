package com.batchmaster.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties(prefix = "app.batch")
@Validated
public class BatchProperties {

    /** Directory that contains input files (CSV, XML, JSON) */
    @NotNull
    private String inputDir = "classpath:input";

    /** Directory for output/report files */
    @NotNull
    private String outputDir = "${java.io.tmpdir}/batch-output";

    /** Chunk size for all steps (overridable per-job via JobParameters) */
    @Min(1)
    private int chunkSize = 100;

    /** Thread-pool size for partitioned/parallel steps */
    @Min(1)
    private int partitionGridSize = 4;

    /** Max skip limit for import jobs */
    @Min(0)
    private int skipLimit = 10;

    /** Max retry attempts for retryable exceptions */
    @Min(0)
    private int retryLimit = 3;

    /** Backoff delay in ms between retries */
    @Min(0)
    private long retryBackoffMs = 1000;

    /** Whether to run jobs on startup automatically */
    private boolean runOnStartup = false;

    public String getInputDir() { return inputDir; }
    public void setInputDir(String inputDir) { this.inputDir = inputDir; }
    public String getOutputDir() { return outputDir; }
    public void setOutputDir(String outputDir) { this.outputDir = outputDir; }
    public int getChunkSize() { return chunkSize; }
    public void setChunkSize(int chunkSize) { this.chunkSize = chunkSize; }
    public int getPartitionGridSize() { return partitionGridSize; }
    public void setPartitionGridSize(int partitionGridSize) { this.partitionGridSize = partitionGridSize; }
    public int getSkipLimit() { return skipLimit; }
    public void setSkipLimit(int skipLimit) { this.skipLimit = skipLimit; }
    public int getRetryLimit() { return retryLimit; }
    public void setRetryLimit(int retryLimit) { this.retryLimit = retryLimit; }
    public long getRetryBackoffMs() { return retryBackoffMs; }
    public void setRetryBackoffMs(long retryBackoffMs) { this.retryBackoffMs = retryBackoffMs; }
    public boolean isRunOnStartup() { return runOnStartup; }
    public void setRunOnStartup(boolean runOnStartup) { this.runOnStartup = runOnStartup; }
}
