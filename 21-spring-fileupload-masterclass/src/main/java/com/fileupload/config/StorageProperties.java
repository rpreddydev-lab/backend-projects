package com.fileupload.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.List;

/**
 * Strongly-typed configuration properties for the file upload application.
 *
 * <p>Bound from {@code app.storage.*} in {@code application.yml}.
 * Demonstrates {@link ConfigurationProperties} best practice with validation.
 */
@ConfigurationProperties(prefix = "app.storage")
@Validated
public class StorageProperties {

    /** Which backend to use: LOCAL or S3 */
    @NotNull
    private Backend active = Backend.LOCAL;

    private Local local = new Local();
    private S3 s3 = new S3();
    private Upload upload = new Upload();

    public enum Backend { LOCAL, S3 }

    // ── Local filesystem ───────────────────────────────────────────────────

    public static class Local {
        /** Root directory for uploaded files. */
        @NotBlank
        private String rootDir = "${java.io.tmpdir}/fileupload-masterclass";

        public String getRootDir() { return rootDir; }
        public void setRootDir(String rootDir) { this.rootDir = rootDir; }
    }

    // ── AWS S3 ─────────────────────────────────────────────────────────────

    public static class S3 {
        @NotBlank
        private String bucketName = "fileupload-masterclass";

        private String region = "eu-west-1";

        /** Override endpoint for LocalStack / MinIO in dev/test. */
        private String endpointOverride;

        /** Duration in minutes for pre-signed URL validity. */
        @Positive
        private int presignedUrlExpiryMinutes = 60;

        public String getBucketName() { return bucketName; }
        public void setBucketName(String bucketName) { this.bucketName = bucketName; }

        public String getRegion() { return region; }
        public void setRegion(String region) { this.region = region; }

        public String getEndpointOverride() { return endpointOverride; }
        public void setEndpointOverride(String endpointOverride) { this.endpointOverride = endpointOverride; }

        public int getPresignedUrlExpiryMinutes() { return presignedUrlExpiryMinutes; }
        public void setPresignedUrlExpiryMinutes(int presignedUrlExpiryMinutes) {
            this.presignedUrlExpiryMinutes = presignedUrlExpiryMinutes;
        }
    }

    // ── Upload restrictions ────────────────────────────────────────────────

    public static class Upload {
        /** Maximum single-file size in bytes (default 500 MB). */
        @Positive
        private long maxFileSizeBytes = 500 * 1024 * 1024L;

        /** Maximum total request size in bytes (default 1 GB). */
        @Positive
        private long maxRequestSizeBytes = 1024 * 1024 * 1024L;

        /**
         * Allowed MIME types. Empty list means all types allowed.
         * Example: image/jpeg, image/png, application/pdf
         */
        private List<String> allowedContentTypes = List.of();

        /**
         * Allowed file extensions (without dot). Empty = all allowed.
         * Example: jpg, png, pdf, docx
         */
        private List<String> allowedExtensions = List.of();

        /** How many minutes a chunked upload session may stay open before being abandoned. */
        @Positive
        private int chunkedUploadTimeoutMinutes = 60;

        /** How many days before unused files are automatically deleted. 0 = never. */
        private int autoDeleteAfterDays = 0;

        public long getMaxFileSizeBytes() { return maxFileSizeBytes; }
        public void setMaxFileSizeBytes(long maxFileSizeBytes) { this.maxFileSizeBytes = maxFileSizeBytes; }

        public long getMaxRequestSizeBytes() { return maxRequestSizeBytes; }
        public void setMaxRequestSizeBytes(long maxRequestSizeBytes) { this.maxRequestSizeBytes = maxRequestSizeBytes; }

        public List<String> getAllowedContentTypes() { return allowedContentTypes; }
        public void setAllowedContentTypes(List<String> allowedContentTypes) {
            this.allowedContentTypes = allowedContentTypes;
        }

        public List<String> getAllowedExtensions() { return allowedExtensions; }
        public void setAllowedExtensions(List<String> allowedExtensions) {
            this.allowedExtensions = allowedExtensions;
        }

        public int getChunkedUploadTimeoutMinutes() { return chunkedUploadTimeoutMinutes; }
        public void setChunkedUploadTimeoutMinutes(int chunkedUploadTimeoutMinutes) {
            this.chunkedUploadTimeoutMinutes = chunkedUploadTimeoutMinutes;
        }

        public int getAutoDeleteAfterDays() { return autoDeleteAfterDays; }
        public void setAutoDeleteAfterDays(int autoDeleteAfterDays) {
            this.autoDeleteAfterDays = autoDeleteAfterDays;
        }
    }

    // ── Root accessors ─────────────────────────────────────────────────────

    public Backend getActive() { return active; }
    public void setActive(Backend active) { this.active = active; }

    public Local getLocal() { return local; }
    public void setLocal(Local local) { this.local = local; }

    public S3 getS3() { return s3; }
    public void setS3(S3 s3) { this.s3 = s3; }

    public Upload getUpload() { return upload; }
    public void setUpload(Upload upload) { this.upload = upload; }
}
