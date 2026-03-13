package com.fileupload.dto;

import com.fileupload.domain.FileStatus;
import com.fileupload.domain.StorageBackend;

import java.time.Instant;

/**
 * DTO returned to clients after upload or for metadata queries.
 */
public record FileMetadataDto(
    String id,
    String originalFilename,
    String contentType,
    long sizeBytes,
    String checksumSha256,
    StorageBackend storageBackend,
    FileStatus status,
    String ownerId,
    String category,
    long downloadCount,
    Instant expiresAt,
    Instant createdAt,
    Instant updatedAt,

    /** Pre-signed download URL (populated when requested via S3 backend). */
    String presignedDownloadUrl
) {}
