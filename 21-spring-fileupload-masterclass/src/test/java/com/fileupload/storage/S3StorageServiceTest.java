package com.fileupload.storage;

import org.junit.jupiter.api.*;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.localstack.LocalStackContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.*;
import static org.testcontainers.containers.localstack.LocalStackContainer.Service.S3;

/**
 * Integration test for {@link S3StorageService} using a real LocalStack container.
 */
@Testcontainers
@DisplayName("S3StorageService integration tests (LocalStack)")
class S3StorageServiceTest {

    private static final String BUCKET = "test-bucket";

    @Container
    static LocalStackContainer localstack = new LocalStackContainer(
        DockerImageName.parse("localstack/localstack:3.3"))
        .withServices(S3);

    private S3StorageService s3StorageService;
    private S3Client s3Client;

    @BeforeEach
    void setUp() {
        s3Client = S3Client.builder()
            .endpointOverride(localstack.getEndpointOverride(S3))
            .credentialsProvider(StaticCredentialsProvider.create(
                AwsBasicCredentials.create(
                    localstack.getAccessKey(), localstack.getSecretKey())))
            .region(Region.of(localstack.getRegion()))
            .forcePathStyle(true)
            .build();

        S3Presigner presigner = S3Presigner.builder()
            .endpointOverride(localstack.getEndpointOverride(S3))
            .credentialsProvider(StaticCredentialsProvider.create(
                AwsBasicCredentials.create(
                    localstack.getAccessKey(), localstack.getSecretKey())))
            .region(Region.of(localstack.getRegion()))
            .build();

        // Create the bucket manually (the service's @PostConstruct does this via headBucket)
        s3Client.createBucket(CreateBucketRequest.builder().bucket(BUCKET).build());

        s3StorageService = new S3StorageService(s3Client, presigner, BUCKET);
    }

    // ── store & retrieve ──────────────────────────────────────────────────────

    @Test
    @DisplayName("store() and retrieve() round-trip")
    void storeAndRetrieve_roundTrip() throws IOException {
        String key     = "test/hello.txt";
        byte[] content = "Hello, S3!".getBytes(StandardCharsets.UTF_8);

        s3StorageService.store(key, new ByteArrayInputStream(content), "text/plain", content.length);

        try (var stream = s3StorageService.retrieve(key)) {
            assertThat(new String(stream.readAllBytes())).isEqualTo("Hello, S3!");
        }
    }

    @Test
    @DisplayName("exists() returns true after store, false before")
    void exists_detectsPresence() throws IOException {
        String key = "probe/exists-test.bin";
        assertThat(s3StorageService.exists(key)).isFalse();

        s3StorageService.store(key, new ByteArrayInputStream(new byte[]{1, 2, 3}),
            "application/octet-stream", 3L);

        assertThat(s3StorageService.exists(key)).isTrue();
    }

    @Test
    @DisplayName("getSize() returns the correct object size")
    void getSize_correct() throws IOException {
        String key     = "size/file.bin";
        byte[] content = new byte[1024];
        s3StorageService.store(key, new ByteArrayInputStream(content),
            "application/octet-stream", content.length);

        assertThat(s3StorageService.getSize(key)).isEqualTo(java.util.Optional.of(1024L));
    }

    // ── range retrieve ────────────────────────────────────────────────────────

    @Test
    @DisplayName("retrieveRange() returns the correct byte slice")
    void retrieveRange_correctSlice() throws IOException {
        String key     = "range/data.bin";
        byte[] content = "ABCDEFGHIJ".getBytes(StandardCharsets.UTF_8);  // 10 bytes
        s3StorageService.store(key, new ByteArrayInputStream(content),
            "text/plain", content.length);

        // Read bytes 2-6 = "CDEFG"
        try (var stream = s3StorageService.retrieveRange(key, 2, 6)) {
            byte[] slice = stream.readAllBytes();
            assertThat(new String(slice)).isEqualTo("CDEFG");
        }
    }

    // ── delete ────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("delete() removes the object from S3")
    void delete_removesObject() throws IOException {
        String key = "delete/toremove.txt";
        s3StorageService.store(key, new ByteArrayInputStream("bye".getBytes()),
            "text/plain", 3L);
        assertThat(s3StorageService.exists(key)).isTrue();

        s3StorageService.delete(key);

        assertThat(s3StorageService.exists(key)).isFalse();
    }

    // ── presigned URLs ────────────────────────────────────────────────────────

    @Test
    @DisplayName("generatePresignedDownloadUrl() returns a non-blank URL")
    void presignedDownloadUrl_notBlank() throws IOException {
        String key = "presign/file.txt";
        s3StorageService.store(key, new ByteArrayInputStream("data".getBytes()),
            "text/plain", 4L);

        String url = s3StorageService.generatePresignedDownloadUrl(key, 30).orElseThrow();
        assertThat(url).isNotBlank().startsWith("http");
    }

    @Test
    @DisplayName("generatePresignedUploadUrl() returns a non-blank URL")
    void presignedUploadUrl_notBlank() {
        String url = s3StorageService.generatePresignedUploadUrl(
            "presign/upload.txt", "text/plain", 15).orElseThrow();
        assertThat(url).isNotBlank().startsWith("http");
    }
}
