package com.fileupload.service;

import com.fileupload.domain.FileMetadata;
import com.fileupload.domain.FileStatus;
import com.fileupload.domain.StorageBackend;
import com.fileupload.dto.ChunkUploadResponse;
import com.fileupload.dto.FileMetadataDto;
import com.fileupload.dto.PresignedUrlResponse;
import com.fileupload.dto.UploadResponse;
import com.fileupload.exception.FileNotFoundException;
import com.fileupload.exception.FileNotAvailableException;
import com.fileupload.exception.StorageException;
import com.fileupload.repository.FileMetadataRepository;
import com.fileupload.storage.StorageService;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.time.Instant;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Service
@Transactional
public class FileService {

    private static final Logger log = LoggerFactory.getLogger(FileService.class);

    private final FileMetadataRepository repository;
    private final StorageService storageService;
    private final FileValidationService validationService;
    private final Counter uploadCounter;
    private final Counter errorCounter;
    private final DistributionSummary uploadSizeSummary;

    public FileService(FileMetadataRepository repository,
                       StorageService storageService,
                       FileValidationService validationService,
                       MeterRegistry meterRegistry) {
        this.repository = repository;
        this.storageService = storageService;
        this.validationService = validationService;
        this.uploadCounter = Counter.builder("file.uploads.total")
            .description("Total number of file uploads")
            .register(meterRegistry);
        this.errorCounter = Counter.builder("file.uploads.errors")
            .description("Total number of upload errors")
            .register(meterRegistry);
        this.uploadSizeSummary = DistributionSummary.builder("file.upload.size.bytes")
            .description("Distribution of uploaded file sizes in bytes")
            .baseUnit("bytes")
            .register(meterRegistry);
    }

    // ── Single file upload ────────────────────────────────────────────────────

    public UploadResponse uploadFile(MultipartFile file, String ownerId, String category) {
        validationService.validate(file);
        String safeFilename = validationService.sanitizeFilename(file.getOriginalFilename());
        String storageKey = UUID.randomUUID() + "_" + safeFilename;
        FileMetadata metadata = new FileMetadata();
        metadata.setOriginalFilename(safeFilename);
        metadata.setStorageKey(storageKey);
        metadata.setContentType(file.getContentType());
        metadata.setSizeBytes(file.getSize());
        metadata.setOwnerId(ownerId);
        metadata.setCategory(category);
        metadata.setStorageBackend(StorageBackend.LOCAL);
        metadata.setStatus(FileStatus.UPLOADING);
        repository.save(metadata);
        try {
            String checksum = computeChecksumAndStore(file.getInputStream(), storageKey, file.getContentType(), file.getSize());
            metadata.setChecksumSha256(checksum);
            metadata.setStatus(FileStatus.AVAILABLE);
            repository.save(metadata);
            uploadCounter.increment();
            uploadSizeSummary.record(file.getSize());
            log.info("Uploaded file '{}' -> key='{}' size={}", safeFilename, storageKey, file.getSize());
            return UploadResponse.of(
                metadata.getId(), safeFilename, file.getContentType(),
                file.getSize(), checksum,
                "/api/files/" + metadata.getId() + "/content", null);
        } catch (Exception ex) {
            metadata.setStatus(FileStatus.FAILED);
            metadata.setFailureReason(ex.getMessage());
            repository.save(metadata);
            errorCounter.increment();
            throw new StorageException("Failed to store file: " + ex.getMessage(), ex);
        }
    }

    // ── Multiple file upload (parallel) ──────────────────────────────────────

    @Async
    public CompletableFuture<List<UploadResponse>> uploadMultiple(List<MultipartFile> files,
                                                                   String ownerId,
                                                                   String category) {
        List<UploadResponse> results = new ArrayList<>();
        for (MultipartFile file : files) {
            try {
                results.add(uploadFile(file, ownerId, category));
            } catch (Exception ex) {
                log.warn("Skipping file '{}' due to error: {}", file.getOriginalFilename(), ex.getMessage());
                results.add(UploadResponse.of(null, file.getOriginalFilename(),
                    file.getContentType(), file.getSize(), null, null, null));
            }
        }
        return CompletableFuture.completedFuture(results);
    }

    // ── Chunked / resumable upload ────────────────────────────────────────────

    public ChunkUploadResponse uploadChunk(String fileId, InputStream chunkStream,
                                            long rangeStart, long rangeEnd, long totalSize) {
        FileMetadata metadata = findById(fileId);
        if (metadata.getStatus() != FileStatus.UPLOADING) {
            throw new FileNotAvailableException(fileId, metadata.getStatus());
        }
        validationService.validateFileSize(totalSize);
        try {
            storageService.storeChunk(metadata.getStorageKey(), chunkStream, rangeStart, rangeEnd, totalSize);
            long received = rangeEnd + 1;
            metadata.setBytesReceived(received);
            boolean complete = received >= totalSize;
            if (complete) {
                metadata.setStatus(FileStatus.AVAILABLE);
                metadata.setSizeBytes(totalSize);
                uploadCounter.increment();
                uploadSizeSummary.record(totalSize);
            }
            repository.save(metadata);
            return new ChunkUploadResponse(fileId, received, totalSize, complete,
                complete ? "Upload complete" : "Chunk received");
        } catch (StorageException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new StorageException("Failed to store chunk: " + ex.getMessage(), ex);
        }
    }

    /**
     * Initiates a chunked upload session — creates UPLOADING metadata record and returns fileId.
     */
    public String initiateChunkedUpload(String originalFilename, String contentType,
                                         String ownerId, String category) {
        String safe = validationService.sanitizeFilename(originalFilename);
        String storageKey = UUID.randomUUID() + "_" + safe;
        FileMetadata metadata = new FileMetadata();
        metadata.setOriginalFilename(safe);
        metadata.setStorageKey(storageKey);
        metadata.setContentType(contentType);
        metadata.setOwnerId(ownerId);
        metadata.setCategory(category);
        metadata.setStorageBackend(StorageBackend.LOCAL);
        metadata.setStatus(FileStatus.UPLOADING);
        metadata.setBytesReceived(0L);
        return repository.save(metadata).getId();
    }

    // ── Download ──────────────────────────────────────────────────────────────

    @Transactional
    public InputStream downloadFile(String fileId) {
        FileMetadata metadata = findAvailable(fileId);
        repository.incrementDownloadCount(fileId, Instant.now());
        try {
            return storageService.retrieve(metadata.getStorageKey());
        } catch (StorageException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new StorageException("Failed to retrieve file: " + ex.getMessage(), ex);
        }
    }

    @Transactional
    public InputStream downloadFileRange(String fileId, long rangeStart, long rangeEnd) {
        FileMetadata metadata = findAvailable(fileId);
        repository.incrementDownloadCount(fileId, Instant.now());
        try {
            return storageService.retrieveRange(metadata.getStorageKey(), rangeStart, rangeEnd);
        } catch (StorageException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new StorageException("Failed to retrieve file range: " + ex.getMessage(), ex);
        }
    }

    /**
     * Streams a ZIP archive of the requested files to the given OutputStream.
     * Written directly to avoid loading everything into memory.
     */
    @Transactional
    public void downloadZip(List<String> fileIds, OutputStream out) throws IOException {
        try (ZipOutputStream zos = new ZipOutputStream(out)) {
            for (String fileId : fileIds) {
                FileMetadata metadata;
                try {
                    metadata = findAvailable(fileId);
                } catch (Exception ex) {
                    log.warn("Skipping file {} in ZIP: {}", fileId, ex.getMessage());
                    continue;
                }
                ZipEntry entry = new ZipEntry(metadata.getOriginalFilename());
                entry.setSize(metadata.getSizeBytes());
                zos.putNextEntry(entry);
                try (InputStream is = storageService.retrieve(metadata.getStorageKey())) {
                    is.transferTo(zos);
                }
                zos.closeEntry();
                repository.incrementDownloadCount(fileId, Instant.now());
            }
        }
    }

    // ── Metadata & management ─────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public FileMetadataDto getMetadata(String fileId) {
        return toDto(findById(fileId));
    }

    @Transactional(readOnly = true)
    public Page<FileMetadataDto> listFiles(String ownerId, Pageable pageable) {
        return repository.findByOwnerId(ownerId, pageable).map(this::toDto);
    }

    @Transactional(readOnly = true)
    public Page<FileMetadataDto> listFilesByStatus(FileStatus status, Pageable pageable) {
        return repository.findByStatus(status, pageable).map(this::toDto);
    }

    public void deleteFile(String fileId) {
        FileMetadata metadata = findById(fileId);
        metadata.setStatus(FileStatus.DELETED);
        repository.save(metadata);
        asyncPhysicalDelete(metadata.getStorageKey());
    }

    public PresignedUrlResponse generatePresignedDownloadUrl(String fileId, int expiryMinutes) {
        FileMetadata metadata = findAvailable(fileId);
        String url = storageService.generatePresignedDownloadUrl(metadata.getStorageKey(), expiryMinutes)
            .orElseThrow(() -> new com.fileupload.exception.StorageException(
                "Pre-signed URL not supported by the active storage backend"));
        return new PresignedUrlResponse(fileId, url, "DOWNLOAD", expiryMinutes, "Pre-signed URL generated");
    }

    public PresignedUrlResponse generatePresignedUploadUrl(String originalFilename,
                                                            String contentType,
                                                            int expiryMinutes) {
        String safe = validationService.sanitizeFilename(originalFilename);
        String storageKey = UUID.randomUUID() + "_" + safe;
        String url = storageService.generatePresignedUploadUrl(storageKey, contentType, expiryMinutes)
            .orElseThrow(() -> new com.fileupload.exception.StorageException(
                "Pre-signed upload URL not supported by the active storage backend"));
        // Create a placeholder metadata record so we can track it
        FileMetadata metadata = new FileMetadata();
        metadata.setOriginalFilename(safe);
        metadata.setStorageKey(storageKey);
        metadata.setContentType(contentType);
        metadata.setStorageBackend(StorageBackend.S3);
        metadata.setStatus(FileStatus.UPLOADING);
        repository.save(metadata);
        return new PresignedUrlResponse(metadata.getId(), url, "UPLOAD", expiryMinutes,
            "Use this URL to upload directly to S3");
    }

    // ── Helper methods ────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public FileMetadata findById(String fileId) {
        return repository.findById(fileId)
            .orElseThrow(() -> new FileNotFoundException(fileId));
    }

    @Transactional(readOnly = true)
    public FileMetadata findAvailable(String fileId) {
        FileMetadata metadata = findById(fileId);
        if (metadata.getStatus() != FileStatus.AVAILABLE) {
            throw new FileNotAvailableException(fileId, metadata.getStatus());
        }
        return metadata;
    }

    @Async
    protected void asyncPhysicalDelete(String storageKey) {
        try {
            storageService.delete(storageKey);
            log.info("Physically deleted storage key '{}'", storageKey);
        } catch (Exception ex) {
            log.error("Failed to physically delete storage key '{}': {}", storageKey, ex.getMessage());
        }
    }

    private String computeChecksumAndStore(InputStream inputStream, String storageKey,
                                            String contentType, long sizeBytes) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        // Wrap stream to compute digest while also feeding it to storage
        ByteArrayOutputStream buffer = new ByteArrayOutputStream((int) Math.min(sizeBytes, 8 * 1024 * 1024));
        byte[] chunk = new byte[8192];
        int read;
        while ((read = inputStream.read(chunk)) != -1) {
            digest.update(chunk, 0, read);
            buffer.write(chunk, 0, read);
        }
        storageService.store(storageKey, new ByteArrayInputStream(buffer.toByteArray()), contentType, sizeBytes);
        return HexFormat.of().formatHex(digest.digest());
    }

    private FileMetadataDto toDto(FileMetadata m) {
        return new FileMetadataDto(
            m.getId(), m.getOriginalFilename(), m.getContentType(),
            m.getSizeBytes(), m.getChecksumSha256(), m.getStorageBackend(),
            m.getStatus(), m.getOwnerId(), m.getCategory(),
            m.getDownloadCount(), m.getExpiresAt(), m.getCreatedAt(),
            m.getUpdatedAt(), null);
    }
}
