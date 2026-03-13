package com.fileupload.service;

import com.fileupload.domain.FileMetadata;
import com.fileupload.domain.FileStatus;
import com.fileupload.repository.FileMetadataRepository;
import com.fileupload.storage.StorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Scheduled service that cleans up:
 * <ul>
 *   <li>Files whose {@code expiresAt} timestamp is in the past</li>
 *   <li>Stale UPLOADING records that exceed the configured timeout</li>
 * </ul>
 */
@Service
public class FileCleanupService {

    private static final Logger log = LoggerFactory.getLogger(FileCleanupService.class);

    private final FileMetadataRepository repository;
    private final StorageService storageService;

    public FileCleanupService(FileMetadataRepository repository, StorageService storageService) {
        this.repository = repository;
        this.storageService = storageService;
    }

    /**
     * Runs daily at 02:00 — removes files past their expiry date.
     */
    @Scheduled(cron = "0 0 2 * * *")
    @Transactional
    public void cleanupExpiredFiles() {
        List<FileMetadata> expired = repository.findExpired(Instant.now());
        if (expired.isEmpty()) {
            log.debug("No expired files found");
            return;
        }
        log.info("Cleaning up {} expired file(s)", expired.size());
        for (FileMetadata file : expired) {
            softDeleteAndPurge(file, "expired");
        }
    }

    /**
     * Runs every hour — removes UPLOADING records stale for more than 2 hours (no activity).
     */
    @Scheduled(cron = "0 0 * * * *")
    @Transactional
    public void cleanupStaleUploads() {
        Instant cutoff = Instant.now().minusSeconds(2 * 3600);
        List<FileMetadata> stale = repository.findStaleUploads(cutoff);
        if (stale.isEmpty()) {
            log.debug("No stale uploads found");
            return;
        }
        log.info("Cleaning up {} stale upload(s)", stale.size());
        for (FileMetadata file : stale) {
            softDeleteAndPurge(file, "stale upload");
        }
    }

    /**
     * Runs every 15 minutes — deletes storage objects for records already marked DELETED
     * (in case a previous async-delete failed).
     */
    @Scheduled(fixedDelay = 15 * 60 * 1000)
    @Transactional
    public void purgePhysicallyDeletedRecords() {
        List<FileMetadata> deletedRecords = repository.findByStatus(FileStatus.DELETED,
            org.springframework.data.domain.Pageable.ofSize(100)).getContent();
        for (FileMetadata file : deletedRecords) {
            try {
                if (storageService.exists(file.getStorageKey())) {
                    storageService.delete(file.getStorageKey());
                    log.info("Purged storage object for already-deleted record '{}'", file.getId());
                }
            } catch (Exception ex) {
                log.warn("Failed to purge storage object for '{}': {}", file.getId(), ex.getMessage());
            }
        }
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private void softDeleteAndPurge(FileMetadata file, String reason) {
        try {
            file.setStatus(FileStatus.DELETED);
            file.setFailureReason("Automatically deleted: " + reason);
            repository.save(file);
            if (storageService.exists(file.getStorageKey())) {
                storageService.delete(file.getStorageKey());
            }
            log.info("Deleted {} file '{}' (key='{}')", reason, file.getId(), file.getStorageKey());
        } catch (Exception ex) {
            log.error("Failed to clean up file '{}': {}", file.getId(), ex.getMessage());
        }
    }
}
