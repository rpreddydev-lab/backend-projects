package com.fileupload.dto;

/**
 * Response for a pre-signed URL generation request.
 */
public record PresignedUrlResponse(
    String fileId,
    String url,
    String urlType,   // DOWNLOAD or UPLOAD
    int expiryMinutes,
    String message
) {}
