package com.native2.listener;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.stereotype.Component;

import java.lang.management.ManagementFactory;
import java.lang.management.RuntimeMXBean;

/**
 * Startup listener that logs JVM startup metrics once the application is ready.
 *
 * In a GraalVM native image the startup time is typically 10-50× faster than JVM mode.
 * This listener demonstrates how to observe that difference programmatically.
 */
@Component
public class NativeStartupListener implements ApplicationListener<ApplicationReadyEvent> {

    private static final Logger log = LoggerFactory.getLogger(NativeStartupListener.class);

    @Override
    public void onApplicationEvent(ApplicationReadyEvent event) {
        RuntimeMXBean runtimeMXBean = ManagementFactory.getRuntimeMXBean();
        long uptimeMs = runtimeMXBean.getUptime();

        String imageKind = isNativeImage() ? "GraalVM Native Image" : "JVM (HotSpot)";

        log.info("=============================================================");
        log.info("  Spring Native Masterclass started");
        log.info("  Runtime  : {}", imageKind);
        log.info("  Uptime   : {} ms", uptimeMs);
        log.info("  Java     : {}", System.getProperty("java.version"));
        log.info("=============================================================");
    }

    /**
     * Returns {@code true} when running inside a GraalVM native image.
     * The system property {@code org.graalvm.nativeimage.imagecode} is set
     * automatically by the native-image runtime.
     */
    private boolean isNativeImage() {
        return System.getProperty("org.graalvm.nativeimage.imagecode") != null;
    }
}
