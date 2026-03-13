package com.bootinternals.lifecycle;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

/**
 * SmartLifecycleBean — demonstrates SmartLifecycle, which gives fine-grained
 * control over start/stop ordering relative to other beans.
 *
 * INTERVIEW KEY POINTS:
 *  1. SmartLifecycle extends Lifecycle + Phased.
 *  2. Beans with LOWER phase start FIRST and stop LAST.
 *  3. Default phase is Integer.MAX_VALUE (last to start, first to stop).
 *  4. isAutoStartup() = true means Spring calls start() automatically.
 *  5. stop(Runnable) must call the callback or the container will hang on shutdown.
 *  6. Use case: start DB connection pools before web tier, stop web tier before DB.
 */
@Slf4j
@Component
public class SmartLifecycleBean implements SmartLifecycle {

    private volatile boolean running = false;

    @Override
    public int getPhase() {
        return 100; // low phase = starts early, stops late
    }

    @Override
    public boolean isAutoStartup() {
        return true; // Spring calls start() without explicit trigger
    }

    @Override
    public void start() {
        running = true;
        log.info("[SMART-LIFECYCLE] start() called — phase={}, this bean starts BEFORE phase>100 beans", getPhase());
    }

    @Override
    public void stop(Runnable callback) {
        log.info("[SMART-LIFECYCLE] stop(callback) called — releasing resources...");
        running = false;
        callback.run(); // MUST call this, otherwise Spring shutdown will block
        log.info("[SMART-LIFECYCLE] stop complete, callback invoked");
    }

    @Override
    public void stop() {
        running = false;
        log.info("[SMART-LIFECYCLE] stop() called (sync variant)");
    }

    @Override
    public boolean isRunning() {
        return running;
    }
}
