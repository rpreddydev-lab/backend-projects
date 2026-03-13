package com.fileupload.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/**
 * Persisted metadata for every uploaded file.
 *
 * <p>The actual file bytes are stored in the configured {@link StorageBackend}
 * (local filesystem or S3). This entity acts as the source of truth for file
 * identity, lifecycle state, and access control.
 */
@Entity
@Table(name = "file_metadata", indexes = {
    @Index(name = "idx_file_metadata_owner",   columnList = "owner_id"),
    @Index(name = "idx_file_metadata_status",  columnList = "status"),
    @Index(name = "idx_file_metadata_created", columnList = "created_at")
})
public class FileMetadata {

    @Id
    @Column(nullable = false, updatable = false, length = 36)
    private String id;

    /** Original filename as provided by the client. */
    @Column(name = "original_filename", nullable = false)
    private String originalFilename;

    /** Sanitised storage key (UUID-based — prevents path traversal). */
    @Column(name = "storage_key", nullable = false, unique = true)
    private String storageKey;

    /** MIME type detected from magic bytes (not blindly trusted from client). */
    @Column(name = "content_type", nullable = false, length = 128)
    private String contentType;

    /** File size in bytes. -1 during chunked upload until complete. */
    @Column(name = "size_bytes")
    private long sizeBytes;

    /** Hash of file content (SHA-256) for deduplication and integrity checks. */
    @Column(name = "checksum_sha256", length = 64)
    private String checksumSha256;

    /** Which storage backend holds the bytes. */
    @Enumerated(EnumType.STRING)
    @Column(name = "storage_backend", nullable = false, length = 16)
    private StorageBackend storageBackend;

    /** Current lifecycle status. */
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private FileStatus status;

    /** Bucket name (S3) or sub-directory (local). */
    @Column(name = "bucket_or_directory", length = 256)
    private String bucketOrDirectory;

    /** User or system that uploaded this file. */
    @Column(name = "owner_id", length = 128)
    private String ownerId;

    /** Optional: category/tag for grouping files. */
    @Column(name = "category", length = 64)
    private String category;

    /** Number of times this file has been downloaded. */
    @Column(name = "download_count", nullable = false)
    private long downloadCount = 0;

    /** For chunked uploads: how many bytes received so far. */
    @Column(name = "bytes_received")
    private long bytesReceived = 0;

    /** When the file expires and should be deleted by the cleanup job. Null = never. */
    @Column(name = "expires_at")
    private Instant expiresAt;

    /** Human-readable failure message (populated on FAILED / QUARANTINED status). */
    @Column(name = "failure_reason", length = 512)
    private String failureReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void prePersist() {
        if (this.id == null) {
            this.id = UUID.randomUUID().toString();
        }
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.status == null) {
            this.status = FileStatus.UPLOADING;
        }
    }

    @PreUpdate
    void preUpdate() {
        this.updatedAt = Instant.now();
    }

    // ── Getters & Setters ──────────────────────────────────────────────────

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getOriginalFilename() { return originalFilename; }
    public void setOriginalFilename(String originalFilename) { this.originalFilename = originalFilename; }

    public String getStorageKey() { return storageKey; }
    public void setStorageKey(String storageKey) { this.storageKey = storageKey; }

    public String getContentType() { return contentType; }
    public void setContentType(String contentType) { this.contentType = contentType; }

    public long getSizeBytes() { return sizeBytes; }
    public void setSizeBytes(long sizeBytes) { this.sizeBytes = sizeBytes; }

    public String getChecksumSha256() { return checksumSha256; }
    public void setChecksumSha256(String checksumSha256) { this.checksumSha256 = checksumSha256; }

    public StorageBackend getStorageBackend() { return storageBackend; }
    public void setStorageBackend(StorageBackend storageBackend) { this.storageBackend = storageBackend; }

    public FileStatus getStatus() { return status; }
    public void setStatus(FileStatus status) { this.status = status; }

    public String getBucketOrDirectory() { return bucketOrDirectory; }
    public void setBucketOrDirectory(String bucketOrDirectory) { this.bucketOrDirectory = bucketOrDirectory; }

    public String getOwnerId() { return ownerId; }
    public void setOwnerId(String ownerId) { this.ownerId = ownerId; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public long getDownloadCount() { return downloadCount; }
    public void setDownloadCount(long downloadCount) { this.downloadCount = downloadCount; }

    public long getBytesReceived() { return bytesReceived; }
    public void setBytesReceived(long bytesReceived) { this.bytesReceived = bytesReceived; }

    public Instant getExpiresAt() { return expiresAt; }
    public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }

    public String getFailureReason() { return failureReason; }
    public void setFailureReason(String failureReason) { this.failureReason = failureReason; }

    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
