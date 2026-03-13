package com.reportmaster.service;

import com.reportmaster.config.ReportProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;

@Service
public class ReportStorageService {

    private static final Logger log = LoggerFactory.getLogger(ReportStorageService.class);

    private final ReportProperties props;

    public ReportStorageService(ReportProperties props) {
        this.props = props;
    }

    /**
     * Persists report bytes to disk and returns the absolute storage path.
     */
    public String store(String jobId, String extension, byte[] data) {
        try {
            Path dir = Paths.get(props.getStorageDir());
            Files.createDirectories(dir);
            Path filePath = dir.resolve(jobId + "." + extension);
            Files.write(filePath, data, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
            log.info("Stored report {} ({} bytes) at {}", jobId, data.length, filePath);
            return filePath.toAbsolutePath().toString();
        } catch (IOException e) {
            throw new RuntimeException("Failed to store report file for job " + jobId, e);
        }
    }

    /**
     * Loads a stored report as a Spring Resource.
     */
    public Resource load(String storagePath) {
        Path path = Paths.get(storagePath);
        if (!Files.exists(path)) {
            throw new RuntimeException("Report file not found: " + storagePath);
        }
        return new FileSystemResource(path);
    }

    /**
     * Loads a stored report as raw bytes.
     */
    public byte[] loadBytes(String storagePath) {
        try {
            Resource resource = load(storagePath);
            try (InputStream is = resource.getInputStream()) {
                return is.readAllBytes();
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed to read report file: " + storagePath, e);
        }
    }

    /**
     * Deletes the file at the given storage path, ignoring missing files.
     */
    public void delete(String storagePath) {
        if (storagePath == null) return;
        try {
            Path path = Paths.get(storagePath);
            boolean deleted = Files.deleteIfExists(path);
            if (deleted) {
                log.info("Deleted report file: {}", storagePath);
            }
        } catch (IOException e) {
            log.warn("Could not delete report file {}: {}", storagePath, e.getMessage());
        }
    }

    public long sizeOf(String storagePath) {
        try {
            return storagePath != null ? Files.size(Paths.get(storagePath)) : 0L;
        } catch (IOException e) {
            return 0L;
        }
    }
}
