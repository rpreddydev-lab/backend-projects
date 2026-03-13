package com.fileupload;

import com.fileupload.domain.FileStatus;
import com.fileupload.dto.FileMetadataDto;
import com.fileupload.dto.UploadResponse;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.*;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Full-stack integration test with a real PostgreSQL container.
 * Tests the entire HTTP → Service → Storage → Database pipeline.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
@ActiveProfiles("integration")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class FileUploadIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
        .withDatabaseName("fileuploaddb")
        .withUsername("test")
        .withPassword("test");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url",      postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        registry.add("spring.jpa.database-platform",
            () -> "org.hibernate.dialect.PostgreSQLDialect");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
        registry.add("spring.flyway.enabled", () -> "false");
        registry.add("app.storage.active", () -> "LOCAL");
    }

    @LocalServerPort
    int port;

    @Autowired
    TestRestTemplate restTemplate;

    private String baseUrl() {
        return "http://localhost:" + port + "/api/files";
    }

    // ── Upload tests ──────────────────────────────────────────────────────────

    @Test
    @Order(1)
    @DisplayName("POST /api/files — uploads a file and returns 201")
    void uploadSingleFile_returns201() {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new ByteArrayResource("Hello World".getBytes()) {
            @Override public String getFilename() { return "hello.txt"; }
        });
        body.add("ownerId", "user1");
        body.add("category", "docs");

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);

        ResponseEntity<UploadResponse> response = restTemplate.exchange(
            baseUrl(), HttpMethod.POST,
            new HttpEntity<>(body, headers), UploadResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().originalFilename()).isEqualTo("hello.txt");
        assertThat(response.getBody().fileId()).isNotBlank();
    }

    @Test
    @Order(2)
    @DisplayName("POST /api/files — returns 422 for empty file")
    void uploadEmptyFile_returns422() {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new ByteArrayResource(new byte[0]) {
            @Override public String getFilename() { return "empty.txt"; }
        });

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);

        ResponseEntity<String> response = restTemplate.exchange(
            baseUrl(), HttpMethod.POST,
            new HttpEntity<>(body, headers), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    }

    // ── Download tests ────────────────────────────────────────────────────────

    @Test
    @Order(3)
    @DisplayName("GET /api/files/{id}/content — downloads an uploaded file")
    void downloadFile_returnsContent() {
        // First upload a file
        String content = "Download me!";
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new ByteArrayResource(content.getBytes()) {
            @Override public String getFilename() { return "download.txt"; }
        });

        HttpHeaders uploadHeaders = new HttpHeaders();
        uploadHeaders.setContentType(MediaType.MULTIPART_FORM_DATA);

        ResponseEntity<UploadResponse> uploadResponse = restTemplate.exchange(
            baseUrl(), HttpMethod.POST,
            new HttpEntity<>(body, uploadHeaders), UploadResponse.class);

        assertThat(uploadResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String fileId = uploadResponse.getBody().fileId();

        // Then download it
        ResponseEntity<byte[]> downloadResponse = restTemplate.getForEntity(
            baseUrl() + "/" + fileId + "/content", byte[].class);

        assertThat(downloadResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(new String(downloadResponse.getBody())).isEqualTo(content);
    }

    @Test
    @Order(4)
    @DisplayName("GET /api/files/{id}/content with Range header — returns 206")
    void downloadFileRange_returns206() {
        // Upload
        String content = "ABCDEFGHIJ";
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new ByteArrayResource(content.getBytes()) {
            @Override public String getFilename() { return "range.txt"; }
        });
        HttpHeaders uploadHeaders = new HttpHeaders();
        uploadHeaders.setContentType(MediaType.MULTIPART_FORM_DATA);

        String fileId = restTemplate.exchange(
            baseUrl(), HttpMethod.POST,
            new HttpEntity<>(body, uploadHeaders), UploadResponse.class)
            .getBody().fileId();

        // Download range: bytes 0-4 = "ABCDE"
        HttpHeaders rangeHeaders = new HttpHeaders();
        rangeHeaders.set(HttpHeaders.RANGE, "bytes=0-4");

        ResponseEntity<byte[]> rangeResponse = restTemplate.exchange(
            baseUrl() + "/" + fileId + "/content",
            HttpMethod.GET, new HttpEntity<>(rangeHeaders), byte[].class);

        assertThat(rangeResponse.getStatusCode()).isEqualTo(HttpStatus.PARTIAL_CONTENT);
        assertThat(new String(rangeResponse.getBody())).isEqualTo("ABCDE");
    }

    // ── Metadata tests ────────────────────────────────────────────────────────

    @Test
    @Order(5)
    @DisplayName("GET /api/files/{id} — returns file metadata")
    void getMetadata_returnsDto() {
        // Upload a file first
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new ByteArrayResource("meta-test".getBytes()) {
            @Override public String getFilename() { return "meta.txt"; }
        });
        body.add("ownerId", "userA");

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);

        String fileId = restTemplate.exchange(
            baseUrl(), HttpMethod.POST,
            new HttpEntity<>(body, headers), UploadResponse.class)
            .getBody().fileId();

        ResponseEntity<FileMetadataDto> metaResponse = restTemplate.getForEntity(
            baseUrl() + "/" + fileId, FileMetadataDto.class);

        assertThat(metaResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(metaResponse.getBody().status()).isEqualTo(FileStatus.AVAILABLE);
        assertThat(metaResponse.getBody().ownerId()).isEqualTo("userA");
    }

    @Test
    @Order(6)
    @DisplayName("DELETE /api/files/{id} — soft-deletes a file and returns 204")
    void deleteFile_returns204() {
        // Upload
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new ByteArrayResource("to-delete".getBytes()) {
            @Override public String getFilename() { return "delete-me.txt"; }
        });
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);

        String fileId = restTemplate.exchange(
            baseUrl(), HttpMethod.POST,
            new HttpEntity<>(body, headers), UploadResponse.class)
            .getBody().fileId();

        // Delete
        ResponseEntity<Void> deleteResponse = restTemplate.exchange(
            baseUrl() + "/" + fileId, HttpMethod.DELETE,
            HttpEntity.EMPTY, Void.class);

        assertThat(deleteResponse.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        // Verify status changed
        ResponseEntity<FileMetadataDto> meta = restTemplate.getForEntity(
            baseUrl() + "/" + fileId, FileMetadataDto.class);
        assertThat(meta.getBody().status()).isEqualTo(FileStatus.DELETED);
    }

    @Test
    @Order(7)
    @DisplayName("GET /api/files/{id} — returns 404 for unknown file")
    void getMetadata_notFound() {
        ResponseEntity<String> response = restTemplate.getForEntity(
            baseUrl() + "/non-existent-id", String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
