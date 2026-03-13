package com.batchmaster.listener;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.SkipListener;
import org.springframework.stereotype.Component;

/**
 * Logs each skipped item (read skip, process skip, write skip).
 * Demonstrates: SkipListener — invoked for each item that is skipped
 * due to the job's skip policy (e.g., skipLimit + skippable exceptions).
 */
@Component
public class SkipLoggingListener<T, S> implements SkipListener<T, S> {

    private static final Logger log = LoggerFactory.getLogger(SkipLoggingListener.class);

    @Override
    public void onSkipInRead(Throwable t) {
        log.warn("[SKIP-READ]    Skipped item during READ: {}", t.getMessage());
    }

    @Override
    public void onSkipInProcess(T item, Throwable t) {
        log.warn("[SKIP-PROCESS] Skipped item during PROCESS: item={} reason={}",
                item, t.getMessage());
    }

    @Override
    public void onSkipInWrite(S item, Throwable t) {
        log.warn("[SKIP-WRITE]   Skipped item during WRITE: item={} reason={}",
                item, t.getMessage());
    }
}
