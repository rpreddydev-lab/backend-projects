# 21 — Spring File Upload Masterclass

## What Is This Project?

A **complete Spring Boot file upload reference** covering single-file, multi-file,
and resumable/chunked uploads with pluggable storage backends (local filesystem and
AWS S3/LocalStack), strict file validation including magic-byte verification,
SHA-256 checksums, pre-signed URLs, range downloads (HTTP 206), ZIP bundling,
async processing, and Micrometer metrics.

---

## Why Does It Exist?

| Problem | Solution |
|---|---|
| "An attacker renames a `.exe` to `.pdf` — how do I detect that?" | `FileValidationService` — checks magic bytes (file header), not just the `Content-Type` claim or extension |
| "I need to upload 500 MB videos without timeouts" | Chunked (resumable) upload — `POST /api/files/chunked/initiate` + `POST /api/files/{id}/chunks` with `Content-Range` header |
| "How do I switch between local disk and S3 without code changes?" | `StorageService` interface + `@ConditionalOnProperty(app.storage.active)` — swap with one config line |
| "I want clients to download directly from S3 without routing through my app" | `generatePresignedDownloadUrl()` — client gets a time-limited S3 URL |
| "I only need bytes 1000–2000 of a large file" | `retrieveRange()` → HTTP 206 Partial Content with `Content-Range` response header |
| "I want to download multiple files as a ZIP archive" | `FileDownloadController` streams a `ZipOutputStream` directly to the response — no temp file |
| "How do I track upload metrics?" | Micrometer: `file.uploads.total`, `file.uploads.errors`, `file.upload.size.bytes` distribution |

---

## How Is It Implemented?

```
POST /api/files  (multipart/form-data)
│
▼
┌──────────────────────────────────────────────────────┐
│  FileUploadController                                │
│  ├─ Single: @RequestPart("file")                    │
│  ├─ Multiple: @RequestPart("files") + @Async        │
│  └─ Chunked: Content-Range header per chunk         │
└──────────────────────┬───────────────────────────────┘
                       │
                       ▼
┌──────────────────────────────────────────────────────┐
│  FileValidationService                               │
│  ├─ 1. Size check (max 500 MB)                       │
│  ├─ 2. Content-Type whitelist                        │
│  ├─ 3. Extension whitelist + cross-check vs type     │
│  ├─ 4. Magic byte verification                       │
│  └─ 5. sanitizeFilename() — strip path traversal     │
└──────────────────────┬───────────────────────────────┘
                       │
                       ▼
┌──────────────────────────────────────────────────────┐
│  FileService                                         │
│  ├─ Generate UUID storage key                        │
│  ├─ Create FileMetadata (status=UPLOADING)           │
│  ├─ Compute SHA-256 checksum while writing           │
│  ├─ Call StorageService.store()                      │
│  └─ Update status=AVAILABLE / FAILED                 │
└──────────────────────┬───────────────────────────────┘
                       │
          ┌────────────┴────────────┐
          ▼                         ▼
┌───────────────────┐   ┌──────────────────────────────────┐
│ LocalStorageService│   │ S3StorageService                 │
│ @ConditionalOn    │   │ @ConditionalOnProperty(S3)       │
│ (active=LOCAL)    │   │ S3Client.putObject()             │
│ java.nio Files    │   │ S3Presigner (download/upload URL) │
│ RandomAccessFile  │   │ endpointOverride for LocalStack  │
│ (chunked)         │   │                                  │
└───────────────────┘   └──────────────────────────────────┘
```

---

## Table of Contents

1. [Technology Stack](#technology-stack)
2. [Project Structure](#project-structure)
3. [Core Concepts](#core-concepts)
   - [StorageService Strategy Pattern](#1-storageservice-strategy-pattern)
   - [LocalStorageService](#2-localstorageservice)
   - [S3StorageService](#3-s3storageservice)
   - [File Validation — Magic Bytes](#4-file-validation--magic-bytes)
   - [Filename Sanitization](#5-filename-sanitization)
   - [SHA-256 Checksum](#6-sha-256-checksum)
   - [Chunked Resumable Upload](#7-chunked-resumable-upload)
   - [Range Download — HTTP 206](#8-range-download--http-206)
   - [Pre-signed URLs](#9-pre-signed-urls)
   - [ZIP Bundle Download](#10-zip-bundle-download)
   - [Async Multi-File Upload](#11-async-multi-file-upload)
   - [Micrometer Metrics](#12-micrometer-metrics)
4. [REST API Reference](#rest-api-reference)
5. [Running the Application](#running-the-application)
6. [Configuration Reference](#configuration-reference)
7. [Key Learning Points](#key-learning-points)

---

## Technology Stack

| Dependency | Purpose |
|---|---|
| `spring-boot-starter-web` | `MultipartFile`, `StreamingResponseBody` |
| `aws-sdk-java` (S3, v2) | `S3Client`, `S3Presigner`, `PutObjectRequest`, range GET |
| `spring-boot-starter-data-jpa` | `FileMetadata` audit entity |
| H2 / PostgreSQL | In-memory (dev) / PostgreSQL (prod via profile) |
| Flyway | Production schema migrations |
| Micrometer + Prometheus | Upload counters and size distribution |
| Testcontainers | Integration tests against real S3/LocalStack |

---

## Project Structure

```
21-spring-fileupload-masterclass/
└── src/main/java/com/fileupload/
    ├── config/
    │   ├── AppConfig.java              # @EnableAsync thread pool
    │   ├── StorageProperties.java      # @ConfigurationProperties app.storage.*
    │   └── StorageHealthIndicator.java # HealthIndicator: checks storage.exists()
    ├── controller/
    │   ├── FileUploadController.java   # /api/files — upload endpoints
    │   ├── FileDownloadController.java # /api/files/{id}/content — download, range, zip
    │   └── FileManagementController.java # /api/files — list, delete, metadata
    ├── domain/
    │   ├── FileMetadata.java           # JPA entity: key, name, size, checksum, status
    │   ├── FileStatus.java             # UPLOADING | AVAILABLE | FAILED | DELETED
    │   └── StorageBackend.java         # LOCAL | S3
    ├── dto/
    │   ├── UploadResponse.java         # id, filename, contentType, size, checksum, downloadUrl
    │   ├── ChunkUploadResponse.java    # fileId, received, complete, percentage
    │   ├── PresignedUrlResponse.java   # presignedUrl, expiresAt
    │   └── FileMetadataDto.java        # flat DTO for list responses
    ├── exception/
    │   ├── FileValidationException.java
    │   ├── FileNotFoundException.java
    │   ├── FileNotAvailableException.java
    │   ├── StorageException.java
    │   └── GlobalExceptionHandler.java # @RestControllerAdvice
    ├── repository/
    │   └── FileMetadataRepository.java
    ├── service/
    │   ├── FileService.java            # Core: upload, download, delete, bulkZip
    │   ├── FileValidationService.java  # Magic bytes + extension + type + size
    │   └── FileCleanupService.java     # @Scheduled purge of old files
    └── storage/
        ├── StorageService.java         # Interface: store, retrieve, delete, presign
        ├── LocalStorageService.java    # Files.copy(), RandomAccessFile (chunks)
        └── S3StorageService.java       # S3Client.putObject(), presigner
```

---

## Core Concepts

### 1. StorageService Strategy Pattern

```java
public interface StorageService {
    String store(String storageKey, InputStream in, String contentType, long sizeBytes);
    void storeChunk(String storageKey, InputStream chunk, long rangeStart, long rangeEnd, long totalSize);
    InputStream retrieve(String storageKey);
    InputStream retrieveRange(String storageKey, long rangeStart, long rangeEnd);
    void delete(String storageKey);
    boolean exists(String storageKey);
    Optional<Long> getSize(String storageKey);
    Optional<String> generatePresignedDownloadUrl(String storageKey, int expiryMinutes);
    Optional<String> generatePresignedUploadUrl(String storageKey, String contentType, int expiryMinutes);
}
```

Exactly one implementation is active based on `app.storage.active`:

```java
@Service
@ConditionalOnProperty(name = "app.storage.active", havingValue = "LOCAL", matchIfMissing = true)
public class LocalStorageService implements StorageService { ... }

@Service
@ConditionalOnProperty(name = "app.storage.active", havingValue = "S3")
public class S3StorageService implements StorageService { ... }
```

---

### 2. LocalStorageService

Files are written to `${java.io.tmpdir}/fileupload-masterclass` (configurable):

```java
@Override
public String store(String storageKey, InputStream in, String contentType, long sizeBytes) {
    Path target = resolveKey(storageKey);  // rootDir + UUID-based key
    Files.createDirectories(target.getParent());
    Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
    return storageKey;
}
```

**Chunked upload** uses `RandomAccessFile.seek(rangeStart)` to write chunks at
the correct byte offset, using a `.part` staging file:

```java
@Override
public void storeChunk(String storageKey, InputStream chunk,
                        long rangeStart, long rangeEnd, long totalSize) {
    Path partFile = resolveKey(storageKey + ".part");
    try (RandomAccessFile raf = new RandomAccessFile(partFile.toFile(), "rw")) {
        raf.seek(rangeStart);          // jump to the byte offset of this chunk
        byte[] buf = new byte[8192];
        int read;
        while ((read = chunk.read(buf)) != -1) {
            raf.write(buf, 0, read);
        }
    }
    // Atomically move .part → final key once all bytes are received
    if (totalSize > 0 && partFile.toFile().length() >= totalSize) {
        Path finalPath = resolveKey(storageKey);
        Files.move(partFile, finalPath,
                   StandardCopyOption.ATOMIC_MOVE,
                   StandardCopyOption.REPLACE_EXISTING);
    }
}
```

**Path traversal protection:**
```java
private Path resolveKey(String storageKey) {
    Path resolved = rootDir.resolve(storageKey).normalize();
    if (!resolved.startsWith(rootDir)) {
        throw new StorageException("Invalid storage key (path traversal): " + storageKey);
    }
    return resolved;
}
```

---

### 3. S3StorageService

```java
@Service
@ConditionalOnProperty(name = "app.storage.active", havingValue = "S3")
public class S3StorageService implements StorageService {

    private final S3Client s3;
    private final S3Presigner presigner;
    private final String bucket;

    public S3StorageService(StorageProperties props) {
        var s3Builder = S3Client.builder()
            .region(Region.of(props.getS3().getRegion()));

        // LocalStack override for dev/test
        if (endpoint != null && !endpoint.isBlank()) {
            s3Builder.endpointOverride(URI.create(endpoint))
                     .forcePathStyle(true);  // required for LocalStack
        }
        this.s3 = s3Builder.build();
    }

    @PostConstruct
    void init() {
        // Auto-create bucket if it doesn't exist
        try {
            s3.headBucket(HeadBucketRequest.builder().bucket(bucket).build());
        } catch (NoSuchBucketException e) {
            s3.createBucket(CreateBucketRequest.builder().bucket(bucket).build());
        }
    }

    @Override
    public String store(String storageKey, InputStream in, String contentType, long sizeBytes) {
        PutObjectRequest req = PutObjectRequest.builder()
            .bucket(bucket).key(storageKey)
            .contentType(contentType)
            .contentLength(sizeBytes > 0 ? sizeBytes : null)
            .build();

        // Use fromInputStream(stream, size) when size is known — more efficient
        RequestBody body = (sizeBytes > 0)
            ? RequestBody.fromInputStream(in, sizeBytes)
            : RequestBody.fromContentProvider(() -> in, contentType);

        s3.putObject(req, body);
        return storageKey;
    }

    @Override
    public InputStream retrieveRange(String storageKey, long rangeStart, long rangeEnd) {
        String rangeHeader = (rangeEnd < 0)
            ? "bytes=" + rangeStart + "-"
            : "bytes=" + rangeStart + "-" + rangeEnd;

        return s3.getObject(
            GetObjectRequest.builder()
                .bucket(bucket).key(storageKey)
                .range(rangeHeader)          // S3 native range request
                .build(),
            ResponseTransformer.toInputStream()
        );
    }
}
```

---

### 4. File Validation — Magic Bytes

The most important security check: verify the first bytes of the file match the
claimed content type. Prevents uploading `malware.exe` renamed to `photo.jpg`:

```java
private static final Map<String, List<byte[]>> MAGIC_BYTES = Map.ofEntries(
    Map.entry("image/jpeg",      List.of(new byte[]{(byte)0xFF, (byte)0xD8, (byte)0xFF})),
    Map.entry("image/png",       List.of(new byte[]{(byte)0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A})),
    Map.entry("application/pdf", List.of(new byte[]{0x25, 0x50, 0x44, 0x46})),  // %PDF
    Map.entry("application/zip", List.of(new byte[]{0x50, 0x4B, 0x03, 0x04})),  // PK
    // ... more types
);

private void validateMagicBytes(MultipartFile file, String contentType) {
    List<byte[]> signatures = MAGIC_BYTES.get(contentType);
    if (signatures == null) return;  // no known signature → skip check

    byte[] header = new byte[8];
    try (InputStream is = file.getInputStream()) {
        is.read(header);
    }

    boolean matches = signatures.stream()
        .anyMatch(sig -> startsWith(header, sig));

    if (!matches) {
        throw new FileValidationException(
            "File content does not match content type '%s' (magic bytes mismatch)".formatted(contentType));
    }
}
```

**Validation pipeline order:** size → content-type whitelist → extension whitelist
→ extension/content-type cross-check → magic bytes.

---

### 5. Filename Sanitization

Prevents path traversal and null-byte injection:

```java
public String sanitizeFilename(String filename) {
    return filename
        .replaceAll("[/\\\\]", "_")   // no path separators
        .replaceAll("[\u0000]", "")   // no null bytes (%00)
        .replaceAll("\\.{2,}", ".")   // no ../../ sequences
        .trim();
}
```

The storage key is always a UUID prefix + sanitized name:
```java
String storageKey = UUID.randomUUID() + "_" + sanitizeFilename(file.getOriginalFilename());
```

---

### 6. SHA-256 Checksum

Computed in a single pass while streaming bytes to storage:

```java
private String computeChecksumAndStore(InputStream in, String storageKey,
                                        String contentType, long size) throws Exception {
    MessageDigest md = MessageDigest.getInstance("SHA-256");
    // Wrap input stream to hash as bytes flow through
    DigestInputStream dis = new DigestInputStream(in, md);
    storageService.store(storageKey, dis, contentType, size);
    return HexFormat.of().formatHex(md.digest());
}
```

The checksum is stored in `FileMetadata.checksumSha256` and returned in
`UploadResponse` — clients can verify file integrity after download.

---

### 7. Chunked Resumable Upload

**Step 1 — Initiate:**
```bash
POST /api/files/chunked/initiate?filename=video.mp4&contentType=video/mp4
```
Returns `fileId` (UUID) for use in subsequent chunk requests.

**Step 2 — Upload each chunk:**
```bash
POST /api/files/{fileId}/chunks
Content-Range: bytes 0-1048575/10485760
Content-Type: video/mp4

[binary chunk data]
```

**Step 3 — Automatic completion:**
When the last chunk fills the total declared size, the `.part` staging file is
atomically moved to the final storage key and `FileStatus` changes to `AVAILABLE`.

```java
@PostMapping(value = "/{fileId}/chunks", consumes = MediaType.APPLICATION_OCTET_STREAM_VALUE)
public ResponseEntity<ChunkUploadResponse> uploadChunk(
    @PathVariable String fileId,
    @RequestHeader("Content-Range") String contentRange,
    InputStream body) {

    // Parse "bytes 0-1048575/10485760"
    long rangeStart = parseStart(contentRange);
    long rangeEnd   = parseEnd(contentRange);
    long totalSize  = parseTotal(contentRange);

    fileService.storeChunk(fileId, body, rangeStart, rangeEnd, totalSize);
    boolean complete = fileService.isChunkUploadComplete(fileId);
    return ResponseEntity.ok(new ChunkUploadResponse(fileId, rangeEnd + 1, complete, ...));
}
```

---

### 8. Range Download — HTTP 206

```java
@GetMapping("/{fileId}/content")
public ResponseEntity<StreamingResponseBody> download(
    @PathVariable String fileId,
    @RequestHeader(value = "Range", required = false) String rangeHeader) {

    FileMetadata meta = fileService.getMetadata(fileId);
    long totalSize = meta.getSizeBytes();

    if (rangeHeader != null) {
        // Parse "bytes=1000-2000"
        long start = parseRangeStart(rangeHeader, totalSize);
        long end   = parseRangeEnd(rangeHeader, totalSize);
        long length = end - start + 1;

        StreamingResponseBody body = out -> {
            try (InputStream in = storageService.retrieveRange(meta.getStorageKey(), start, end)) {
                in.transferTo(out);
            }
        };

        return ResponseEntity.status(HttpStatus.PARTIAL_CONTENT)   // 206
            .header(HttpHeaders.CONTENT_RANGE, "bytes " + start + "-" + end + "/" + totalSize)
            .header(HttpHeaders.ACCEPT_RANGES, "bytes")
            .contentLength(length)
            .body(body);
    }
    // Full download (200)
    ...
}
```

---

### 9. Pre-signed URLs

Direct client upload/download without routing bytes through your app:

```java
// Generate download pre-signed URL (S3 only)
@GetMapping("/{fileId}/presigned-download")
public ResponseEntity<PresignedUrlResponse> getDownloadUrl(@PathVariable String fileId) {
    FileMetadata meta = fileService.getMetadata(fileId);
    Optional<String> url = storageService
        .generatePresignedDownloadUrl(meta.getStorageKey(), 60);

    return url
        .map(u -> ResponseEntity.ok(new PresignedUrlResponse(u, Instant.now().plusSeconds(3600))))
        .orElse(ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build());  // local storage → 501
}
```

S3 implementation:
```java
@Override
public Optional<String> generatePresignedDownloadUrl(String storageKey, int expiryMinutes) {
    GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
        .signatureDuration(Duration.ofMinutes(expiryMinutes))
        .getObjectRequest(r -> r.bucket(bucket).key(storageKey))
        .build();
    return Optional.of(presigner.presignGetObject(presignRequest).url().toString());
}
```

---

### 10. ZIP Bundle Download

Download multiple files as a ZIP archive — streamed directly, no temp file:

```java
@GetMapping("/zip")
public ResponseEntity<StreamingResponseBody> downloadZip(@RequestParam List<String> fileIds) {
    List<FileMetadata> files = fileService.getMetadataList(fileIds);

    StreamingResponseBody body = out -> {
        try (ZipOutputStream zip = new ZipOutputStream(new BufferedOutputStream(out))) {
            for (FileMetadata meta : files) {
                zip.putNextEntry(new ZipEntry(meta.getOriginalFilename()));
                try (InputStream in = storageService.retrieve(meta.getStorageKey())) {
                    in.transferTo(zip);
                }
                zip.closeEntry();
            }
        }
    };

    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"files.zip\"")
        .contentType(MediaType.parseMediaType("application/zip"))
        .body(body);
}
```

---

### 11. Async Multi-File Upload

```java
@Async("fileUploadExecutor")
public CompletableFuture<List<UploadResponse>> uploadMultiple(
    List<MultipartFile> files, String ownerId, String category) {

    List<UploadResponse> results = new ArrayList<>();
    for (MultipartFile file : files) {
        try {
            results.add(uploadFile(file, ownerId, category));
        } catch (Exception ex) {
            log.warn("Skipping '{}': {}", file.getOriginalFilename(), ex.getMessage());
        }
    }
    return CompletableFuture.completedFuture(results);
}
```

The controller returns `CompletableFuture<ResponseEntity<…>>` which Spring MVC
handles with DeferredResult — the HTTP thread is freed while files process.

---

### 12. Micrometer Metrics

```java
this.uploadCounter = Counter.builder("file.uploads.total")
    .description("Total number of file uploads").register(meterRegistry);

this.errorCounter = Counter.builder("file.uploads.errors")
    .description("Total number of upload errors").register(meterRegistry);

this.uploadSizeSummary = DistributionSummary.builder("file.upload.size.bytes")
    .description("Distribution of uploaded file sizes in bytes")
    .baseUnit("bytes")
    .register(meterRegistry);
```

Accessible at `GET /actuator/prometheus` — import the Prometheus dashboard in Grafana.

---

## REST API Reference

**Base URL:** `http://localhost:8080`

| Method | Path | Description |
|---|---|---|
| `POST` | `/api/files` | Single file upload (multipart/form-data) |
| `POST` | `/api/files/multiple` | Multi-file upload (async, returns 201) |
| `POST` | `/api/files/chunked/initiate` | Start a resumable upload session |
| `POST` | `/api/files/{fileId}/chunks` | Upload one chunk (Content-Range header) |
| `GET` | `/api/files/{fileId}/content` | Download file (supports Range header for 206) |
| `GET` | `/api/files/zip?fileIds=a,b,c` | Download files as ZIP archive |
| `GET` | `/api/files/{fileId}/presigned-download` | Get S3 pre-signed download URL |
| `GET` | `/api/files/{fileId}/presigned-upload` | Get S3 pre-signed upload URL |
| `GET` | `/api/files` | Paginated file listing |
| `GET` | `/api/files/{fileId}` | Get file metadata |
| `DELETE` | `/api/files/{fileId}` | Delete file |

### Example Requests

```bash
# Single file upload
curl -X POST http://localhost:8080/api/files \
  -F "file=@/path/to/photo.jpg" \
  -F "ownerId=user123" \
  -F "category=profile"

# Multi-file upload
curl -X POST http://localhost:8080/api/files/multiple \
  -F "files=@doc1.pdf" \
  -F "files=@doc2.pdf"

# Chunked upload — initiate
curl -X POST "http://localhost:8080/api/files/chunked/initiate?filename=video.mp4&contentType=video/mp4"
# Returns: {"fileId":"abc-uuid"}

# Chunked upload — first chunk (bytes 0–1023 of 2048 total)
curl -X POST http://localhost:8080/api/files/abc-uuid/chunks \
  -H "Content-Range: bytes 0-1023/2048" \
  -H "Content-Type: video/mp4" \
  --data-binary @chunk1.bin

# Range download (HTTP 206)
curl -H "Range: bytes=0-1023" http://localhost:8080/api/files/abc-uuid/content

# ZIP download
curl "http://localhost:8080/api/files/zip?fileIds=id1,id2,id3" -o files.zip

# H2 Console
open http://localhost:8080/h2-console
# JDBC URL: jdbc:h2:mem:fileuploaddb
```

---

## Running the Application

### Local dev (default — no credentials needed)

```bash
cd 21-spring-fileupload-masterclass
./mvnw spring-boot:run
```

Files stored in `$TMPDIR/fileupload-masterclass`. H2 in-memory database.

### With LocalStack S3 (no real AWS account)

```bash
# Start LocalStack
docker run -p 4566:4566 -e SERVICES=s3 localstack/localstack

# Run app with S3 profile
./mvnw spring-boot:run -Dspring-boot.run.profiles=s3
```

### With PostgreSQL

```bash
docker run -p 5432:5432 -e POSTGRES_DB=fileuploaddb -e POSTGRES_PASSWORD=postgres postgres:16
./mvnw spring-boot:run -Dspring-boot.run.profiles=postgres
```

---

## Configuration Reference

```yaml
spring:
  servlet:
    multipart:
      max-file-size: 500MB          # per-file limit enforced by Tomcat
      max-request-size: 1GB         # total request size
      file-size-threshold: 2MB      # buffer files > 2MB to disk during upload

app:
  storage:
    active: LOCAL                   # LOCAL | S3

    local:
      root-dir: /tmp/fileupload     # storage root directory

    s3:
      bucket-name: my-bucket
      region: us-east-1
      endpoint-override: http://localhost:4566  # LocalStack; blank for real AWS
      presigned-url-expiry-minutes: 60

    upload:
      max-file-size-bytes: 524288000     # 500 MB
      max-request-size-bytes: 1073741824 # 1 GB
      allowed-content-types:
        - image/jpeg
        - image/png
        - application/pdf
        - video/mp4
      allowed-extensions:
        - jpg
        - jpeg
        - png
        - pdf
        - mp4
      chunked-upload-timeout-minutes: 120
      auto-delete-after-days: 0          # 0 = never auto-delete
```

---

## Key Learning Points

| Concept | File | Key Insight |
|---|---|---|
| Magic byte validation | `FileValidationService.java` | Read first 8 bytes of the uploaded stream; compare against known signatures — prevents content-type spoofing |
| Path traversal prevention | `LocalStorageService.java` | `rootDir.resolve(key).normalize()` + `startsWith(rootDir)` check — always validate resolved paths |
| Chunked upload | `LocalStorageService.storeChunk()` | `RandomAccessFile.seek(rangeStart)` allows writing chunks out-of-order; `.part` staging → `Files.move(ATOMIC_MOVE)` on completion |
| HTTP 206 Partial Content | `FileDownloadController.java` | Parse `Range: bytes=start-end` header; set `Content-Range` + `Accept-Ranges: bytes` response headers; return 206 status |
| S3 pre-signed URLs | `S3StorageService.java` | `S3Presigner.presignGetObject()` with `signatureDuration` — client downloads directly from S3; app never touches the bytes |
| SHA-256 checksum | `FileService.java` | Wrap `InputStream` in `DigestInputStream` — compute hash in a single pass while streaming to storage |
| ZIP streaming | `FileDownloadController.java` | `ZipOutputStream` wrapping `StreamingResponseBody` — no temp file; memory-efficient for large bundles |
| `@Async` multi-upload | `FileService.uploadMultiple()` | `CompletableFuture` + `@Async` — HTTP thread freed; Spring MVC defers response |
| `@ConditionalOnProperty` | Provider classes | `matchIfMissing = true` on LOCAL — default bean without any config; S3 requires explicit opt-in |
| `StorageResponseBody` | Download endpoints | `StreamingResponseBody` avoids loading entire file into heap — essential for large file downloads |
