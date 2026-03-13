package com.cloud.masterclass.storage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;

import java.io.InputStream;
import java.net.URL;
import java.time.Duration;
import java.util.List;
import java.util.stream.Collectors;

/**
 * S3 Storage Service — covers all key S3 operations you'll use in production.
 *
 * <p><strong>AWS S3 concepts demonstrated:</strong>
 * <ul>
 *   <li>Bucket creation with versioning and lifecycle policies</li>
 *   <li>Object upload (PutObject) and download (GetObject)</li>
 *   <li>Presigned URLs — time-limited direct download links for clients</li>
 *   <li>Object listing and deletion</li>
 *   <li>Metadata on objects (content-type, custom headers)</li>
 *   <li>Copy/move objects within and across buckets</li>
 * </ul>
 *
 * <p><strong>Security best practices:</strong>
 * <ul>
 *   <li>Bucket is private (Block Public Access enabled via Terraform)</li>
 *   <li>Server-side encryption with AWS KMS (SSE-KMS) configured in Terraform</li>
 *   <li>IAM policy grants only the application's service account (IRSA) access</li>
 *   <li>Presigned URLs expire after 15 minutes</li>
 * </ul>
 */
@Service
public class S3StorageService {

    private static final Logger log = LoggerFactory.getLogger(S3StorageService.class);

    private final S3Client s3Client;
    private final S3Presigner s3Presigner;

    @Value("${aws.s3.bucket-name:cloud-masterclass-orders}")
    private String bucketName;

    @Value("${aws.s3.presigned-url-expiry-minutes:15}")
    private int presignedUrlExpiryMinutes;

    public S3StorageService(S3Client s3Client, S3Presigner s3Presigner) {
        this.s3Client = s3Client;
        this.s3Presigner = s3Presigner;
    }

    // ---------------------------------------------------------------
    // Bucket operations
    // ---------------------------------------------------------------

    /**
     * Creates the S3 bucket if it doesn't already exist.
     * Called on application startup via {@code @PostConstruct} in StorageInitializer.
     */
    public void createBucketIfNotExists() {
        try {
            s3Client.headBucket(HeadBucketRequest.builder().bucket(bucketName).build());
            log.info("S3 bucket '{}' already exists", bucketName);
        } catch (NoSuchBucketException e) {
            log.info("Creating S3 bucket '{}'", bucketName);
            s3Client.createBucket(CreateBucketRequest.builder().bucket(bucketName).build());
            log.info("S3 bucket '{}' created successfully", bucketName);
        }
    }

    // ---------------------------------------------------------------
    // Upload operations
    // ---------------------------------------------------------------

    /**
     * Upload a file/document to S3.
     *
     * <p>S3 key convention: {@code orders/{orderRef}/invoice.pdf}
     *
     * @param key         S3 object key (path within the bucket)
     * @param data        raw bytes to upload
     * @param contentType MIME type (e.g. "application/pdf", "image/png")
     * @return the S3 key of the uploaded object
     */
    public String uploadFile(String key, byte[] data, String contentType) {
        log.info("Uploading {} bytes to s3://{}/{}", data.length, bucketName, key);

        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(bucketName)
                .key(key)
                .contentType(contentType)
                .contentLength((long) data.length)
                // Server-side encryption — in production use SSE-KMS via Terraform bucket policy
                .serverSideEncryption(ServerSideEncryption.AES256)
                .build();

        s3Client.putObject(request, RequestBody.fromBytes(data));
        log.info("Uploaded to s3://{}/{}", bucketName, key);
        return key;
    }

    /**
     * Upload from an InputStream — useful for streaming large files without
     * loading them entirely into memory.
     */
    public String uploadStream(String key, InputStream inputStream, long contentLength, String contentType) {
        log.info("Streaming upload to s3://{}/{} ({} bytes)", bucketName, key, contentLength);

        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(bucketName)
                .key(key)
                .contentType(contentType)
                .contentLength(contentLength)
                .serverSideEncryption(ServerSideEncryption.AES256)
                .build();

        s3Client.putObject(request, RequestBody.fromInputStream(inputStream, contentLength));
        return key;
    }

    // ---------------------------------------------------------------
    // Download operations
    // ---------------------------------------------------------------

    /**
     * Download an object's bytes from S3.
     * Use sparingly — for large files prefer presigned URLs so clients download directly.
     */
    public byte[] downloadFile(String key) {
        log.info("Downloading s3://{}/{}", bucketName, key);

        GetObjectRequest request = GetObjectRequest.builder()
                .bucket(bucketName)
                .key(key)
                .build();

        try (ResponseInputStream<GetObjectResponse> response = s3Client.getObject(request)) {
            return response.readAllBytes();
        } catch (Exception e) {
            throw new RuntimeException("Failed to download from S3: " + key, e);
        }
    }

    /**
     * Generate a presigned URL — a time-limited URL that lets clients download
     * an object directly from S3 without going through the application server.
     *
     * <p>This is the recommended approach for:
     * <ul>
     *   <li>Invoice/report downloads from the frontend</li>
     *   <li>Sharing large files securely without exposing S3 credentials</li>
     *   <li>Reducing application server bandwidth</li>
     * </ul>
     *
     * @param key S3 object key
     * @return presigned URL valid for {@code presignedUrlExpiryMinutes}
     */
    public URL generatePresignedDownloadUrl(String key) {
        log.debug("Generating presigned URL for s3://{}/{}", bucketName, key);

        GetObjectRequest getObjectRequest = GetObjectRequest.builder()
                .bucket(bucketName)
                .key(key)
                .build();

        GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                .signatureDuration(Duration.ofMinutes(presignedUrlExpiryMinutes))
                .getObjectRequest(getObjectRequest)
                .build();

        PresignedGetObjectRequest presignedRequest = s3Presigner.presignGetObject(presignRequest);
        URL url = presignedRequest.url();
        log.debug("Presigned URL generated (expires in {} min): {}", presignedUrlExpiryMinutes, url);
        return url;
    }

    // ---------------------------------------------------------------
    // List & Delete
    // ---------------------------------------------------------------

    /**
     * List all object keys under a given prefix.
     * Example: prefix = "orders/order-123/" lists all files for that order.
     */
    public List<String> listObjects(String prefix) {
        ListObjectsV2Request request = ListObjectsV2Request.builder()
                .bucket(bucketName)
                .prefix(prefix)
                .build();

        ListObjectsV2Response response = s3Client.listObjectsV2(request);
        return response.contents().stream()
                .map(S3Object::key)
                .collect(Collectors.toList());
    }

    /**
     * Delete an object from S3.
     * In production with versioning enabled, this creates a delete marker;
     * the actual data is retained and can be recovered.
     */
    public void deleteFile(String key) {
        log.info("Deleting s3://{}/{}", bucketName, key);
        s3Client.deleteObject(DeleteObjectRequest.builder()
                .bucket(bucketName)
                .key(key)
                .build());
    }

    /**
     * Copy an object within the same bucket (useful for archiving or reorganising).
     */
    public void copyObject(String sourceKey, String destinationKey) {
        log.info("Copying s3://{}/{} -> s3://{}/{}", bucketName, sourceKey, bucketName, destinationKey);
        s3Client.copyObject(CopyObjectRequest.builder()
                .sourceBucket(bucketName)
                .sourceKey(sourceKey)
                .destinationBucket(bucketName)
                .destinationKey(destinationKey)
                .build());
    }

    /**
     * Check whether an object exists in S3.
     */
    public boolean objectExists(String key) {
        try {
            s3Client.headObject(HeadObjectRequest.builder()
                    .bucket(bucketName)
                    .key(key)
                    .build());
            return true;
        } catch (NoSuchKeyException e) {
            return false;
        }
    }

    // ---------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------

    /**
     * Build the S3 key for an order's invoice.
     * Convention: {@code orders/{orderRef}/invoice.pdf}
     */
    public static String invoiceKey(String orderReference) {
        return "orders/" + orderReference + "/invoice.pdf";
    }

    public String getBucketName() {
        return bucketName;
    }
}
