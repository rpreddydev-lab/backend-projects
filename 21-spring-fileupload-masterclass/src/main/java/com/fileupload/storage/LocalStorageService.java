package com.fileupload.storage;

import com.fileupload.config.StorageProperties;
import com.fileupload.exception.StorageException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.io.*;
import java.nio.file.*;
import java.util.Optional;

/**
 * Local filesystem storage backend.
 *
 * <p>All files are stored under {@code app.storage.local.root-dir}.
 * The storage key is used directly as a relative path under that directory,
 * so it MUST be a safe UUID-based string (enforced at the service layer).
 *
 * <p>Chunked uploads use a staging file ({@code .part}) that is atomically
 * moved to the final key once the upload is complete.
 */
@Service
@ConditionalOnProperty(name = "app.storage.active", havingValue = "LOCAL", matchIfMissing = true)
public class LocalStorageService implements StorageService {

    private static final Logger log = LoggerFactory.getLogger(LocalStorageService.class);
    private static final int BUFFER_SIZE = 8192;
    private static final String PART_SUFFIX = ".part";

    private final Path rootDir;

    public LocalStorageService(StorageProperties props) {
        this.rootDir = Paths.get(props.getLocal().getRootDir());
    }

    @PostConstruct
    void init() {
        try {
            Files.createDirectories(rootDir);
            log.info("Local storage initialized at: {}", rootDir.toAbsolutePath());
        } catch (IOException e) {
            throw new StorageException("Cannot create local storage directory: " + rootDir, e);
        }
    }

    @Override
    public String store(String storageKey, InputStream inputStream, String contentType, long sizeBytes) {
        Path target = resolveKey(storageKey);
        try {
            Files.createDirectories(target.getParent());
            Files.copy(inputStream, target, StandardCopyOption.REPLACE_EXISTING);
            log.debug("Stored file: {} ({} bytes)", storageKey, Files.size(target));
            return storageKey;
        } catch (IOException e) {
            throw new StorageException("Failed to store file: " + storageKey, e);
        }
    }

    @Override
    public void storeChunk(String storageKey, InputStream chunk, long rangeStart, long rangeEnd, long totalSize) {
        // Chunks are appended to a .part staging file using RandomAccessFile
        Path partFile = resolveKey(storageKey + PART_SUFFIX);
        try {
            Files.createDirectories(partFile.getParent());
            try (RandomAccessFile raf = new RandomAccessFile(partFile.toFile(), "rw")) {
                raf.seek(rangeStart);
                byte[] buf = new byte[BUFFER_SIZE];
                int bytesRead;
                while ((bytesRead = chunk.read(buf)) != -1) {
                    raf.write(buf, 0, bytesRead);
                }
            }
            log.debug("Chunk stored: {} bytes {}-{}", storageKey, rangeStart, rangeEnd);

            // If this chunk completes the upload, atomically promote to final key
            if (totalSize > 0 && partFile.toFile().length() >= totalSize) {
                Path finalPath = resolveKey(storageKey);
                Files.move(partFile, finalPath, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                log.info("Chunked upload complete: {} ({} bytes)", storageKey, totalSize);
            }
        } catch (IOException e) {
            throw new StorageException("Failed to store chunk for: " + storageKey, e);
        }
    }

    @Override
    public InputStream retrieve(String storageKey) {
        Path file = resolveKey(storageKey);
        try {
            return new BufferedInputStream(Files.newInputStream(file));
        } catch (NoSuchFileException e) {
            throw new StorageException("File not found in local storage: " + storageKey, e);
        } catch (IOException e) {
            throw new StorageException("Failed to open file: " + storageKey, e);
        }
    }

    @Override
    public InputStream retrieveRange(String storageKey, long rangeStart, long rangeEnd) {
        Path file = resolveKey(storageKey);
        try {
            // Use a RandomAccessFile to seek to the start position
            RandomAccessFile raf = new RandomAccessFile(file.toFile(), "r");
            raf.seek(rangeStart);
            long bytesToRead = (rangeEnd < 0) ? (raf.length() - rangeStart) : (rangeEnd - rangeStart + 1);
            return new LimitedInputStream(new BufferedInputStream(new FileInputStream(raf.getFD())), bytesToRead, raf);
        } catch (IOException e) {
            throw new StorageException("Failed to read range from: " + storageKey, e);
        }
    }

    @Override
    public void delete(String storageKey) {
        try {
            Files.deleteIfExists(resolveKey(storageKey));
            log.debug("Deleted file: {}", storageKey);
        } catch (IOException e) {
            throw new StorageException("Failed to delete file: " + storageKey, e);
        }
    }

    @Override
    public boolean exists(String storageKey) {
        return Files.exists(resolveKey(storageKey));
    }

    @Override
    public Optional<Long> getSize(String storageKey) {
        Path file = resolveKey(storageKey);
        if (!Files.exists(file)) return Optional.empty();
        try {
            return Optional.of(Files.size(file));
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    @Override
    public Optional<String> generatePresignedDownloadUrl(String storageKey, int expiryMinutes) {
        // Local storage doesn't support pre-signed URLs
        return Optional.empty();
    }

    @Override
    public Optional<String> generatePresignedUploadUrl(String storageKey, String contentType, int expiryMinutes) {
        return Optional.empty();
    }

    // ── Helpers ────────────────────────────────────────────────────────────

    private Path resolveKey(String storageKey) {
        // Normalise to prevent path traversal (storage keys are UUIDs, but extra safety)
        Path resolved = rootDir.resolve(storageKey).normalize();
        if (!resolved.startsWith(rootDir)) {
            throw new StorageException("Invalid storage key (path traversal detected): " + storageKey);
        }
        return resolved;
    }

    /**
     * An InputStream that reads at most {@code limit} bytes and closes the
     * underlying RandomAccessFile on close to release the file descriptor.
     */
    private static class LimitedInputStream extends FilterInputStream {
        private long remaining;
        private final RandomAccessFile raf;

        LimitedInputStream(InputStream in, long limit, RandomAccessFile raf) {
            super(in);
            this.remaining = limit;
            this.raf = raf;
        }

        @Override
        public int read() throws IOException {
            if (remaining <= 0) return -1;
            int b = super.read();
            if (b >= 0) remaining--;
            return b;
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            if (remaining <= 0) return -1;
            int toRead = (int) Math.min(len, remaining);
            int bytesRead = super.read(b, off, toRead);
            if (bytesRead > 0) remaining -= bytesRead;
            return bytesRead;
        }

        @Override
        public void close() throws IOException {
            super.close();
            raf.close();
        }
    }
}
