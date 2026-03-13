package com.fileupload.dto;

/**
 * Response returned immediately after a successful single-file upload.
 */
public record UploadResponse(
    String fileId,
    String originalFilename,
    String contentType,
    long sizeBytes,
    String checksumSha256,
    String downloadUrl,

    /** Pre-signed S3 URL if the backend is S3, otherwise null. */
    String presignedDownloadUrl,

    String message
) {
    public static UploadResponse of(String fileId, String originalFilename,
                                    String contentType, long sizeBytes,
                                    String checksum, String downloadUrl,
                                    String presignedUrl) {
        return new UploadResponse(
            fileId, originalFilename, contentType, sizeBytes,
            checksum, downloadUrl, presignedUrl,
            "File uploaded successfully"
        );
    }
}
