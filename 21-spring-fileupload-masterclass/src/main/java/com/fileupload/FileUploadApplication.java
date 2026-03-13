package com.fileupload;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Spring Boot File Upload & Download Masterclass
 *
 * <p>Features covered:
 * <ul>
 *   <li>Multipart upload — single file, multiple files, streaming large files</li>
 *   <li>Chunked / resumable upload via Content-Range header</li>
 *   <li>Range-request streaming download (HTTP 206 Partial Content)</li>
 *   <li>ZIP download of multiple files on-the-fly (no temp file)</li>
 *   <li>Local filesystem storage backend</li>
 *   <li>AWS S3 storage backend with Transfer Manager</li>
 *   <li>S3 pre-signed URLs for direct browser upload/download</li>
 *   <li>File type validation — content-type + magic bytes</li>
 *   <li>Async processing with @Async + CompletableFuture</li>
 *   <li>Server-Sent Events (SSE) for upload progress</li>
 *   <li>Scheduled cleanup of expired/orphaned files</li>
 *   <li>Custom Actuator health indicator for storage backends</li>
 *   <li>Micrometer metrics — upload count, size histograms, error rate</li>
 *   <li>PostgreSQL + Flyway for file metadata persistence</li>
 * </ul>
 */
@SpringBootApplication
@EnableAsync
@EnableScheduling
@ConfigurationPropertiesScan
public class FileUploadApplication {

    public static void main(String[] args) {
        SpringApplication.run(FileUploadApplication.class, args);
    }
}
