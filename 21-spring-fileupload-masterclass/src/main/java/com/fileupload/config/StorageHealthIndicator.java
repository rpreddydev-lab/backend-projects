package com.fileupload.config;

import com.fileupload.storage.StorageService;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * Custom Actuator {@link HealthIndicator} for the active storage backend.
 * <p>
 * Exposes health at {@code GET /actuator/health/storage}
 * (enabled via {@code management.endpoint.health.show-details=always}).
 * </p>
 *
 * <p>Strategy: probe the storage backend by checking if a sentinel key exists.
 * If it throws, storage is DOWN.</p>
 */
@Component("storage")
public class StorageHealthIndicator implements HealthIndicator {

    private static final String SENTINEL_KEY = ".health-probe";

    private final StorageService storageService;
    private final StorageProperties storageProperties;

    public StorageHealthIndicator(StorageService storageService,
                                   StorageProperties storageProperties) {
        this.storageService = storageService;
        this.storageProperties = storageProperties;
    }

    @Override
    public Health health() {
        try {
            // Calling exists() is a lightweight, non-destructive probe
            storageService.exists(SENTINEL_KEY);
            return Health.up()
                .withDetail("backend", storageProperties.getActive())
                .withDetail("location", resolveLocation())
                .build();
        } catch (Exception ex) {
            return Health.down()
                .withDetail("backend", storageProperties.getActive())
                .withDetail("error", ex.getMessage())
                .build();
        }
    }

    private String resolveLocation() {
        return switch (storageProperties.getActive()) {
            case LOCAL -> storageProperties.getLocal().getRootDir();
            case S3    -> "s3://" + storageProperties.getS3().getBucketName();
        };
    }
}
