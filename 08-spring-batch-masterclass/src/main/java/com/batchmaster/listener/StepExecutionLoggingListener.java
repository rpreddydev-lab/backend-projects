package com.batchmaster.listener;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.ExitStatus;
import org.springframework.batch.core.StepExecution;
import org.springframework.batch.core.StepExecutionListener;
import org.springframework.stereotype.Component;

/**
 * Logs step metrics before and after each step.
 * Demonstrates: StepExecutionListener.
 */
@Component
public class StepExecutionLoggingListener implements StepExecutionListener {

    private static final Logger log = LoggerFactory.getLogger(StepExecutionLoggingListener.class);

    @Override
    public void beforeStep(StepExecution stepExecution) {
        log.info("  --> STEP STARTING: {}", stepExecution.getStepName());
    }

    @Override
    public ExitStatus afterStep(StepExecution stepExecution) {
        log.info("  <-- STEP FINISHED: {} | status={} | read={} write={} skip={} filter={} commit={} rollback={}",
                stepExecution.getStepName(),
                stepExecution.getStatus(),
                stepExecution.getReadCount(),
                stepExecution.getWriteCount(),
                stepExecution.getSkipCount(),
                stepExecution.getFilterCount(),
                stepExecution.getCommitCount(),
                stepExecution.getRollbackCount());
        return stepExecution.getExitStatus();
    }
}
