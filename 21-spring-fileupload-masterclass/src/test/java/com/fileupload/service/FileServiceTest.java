package com.fileupload.service;

import com.fileupload.config.StorageProperties;
import com.fileupload.domain.FileMetadata;
import com.fileupload.domain.FileStatus;
import com.fileupload.domain.StorageBackend;
import com.fileupload.dto.UploadResponse;
import com.fileupload.exception.FileNotFoundException;
import com.fileupload.exception.FileNotAvailableException;
import com.fileupload.repository.FileMetadataRepository;
import com.fileupload.storage.StorageService;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("FileService unit tests")
class FileServiceTest {

    @Mock FileMetadataRepository repository;
    @Mock StorageService storageService;
    @Mock FileValidationService validationService;

    FileService fileService;

    @BeforeEach
    void setUp() {
        fileService = new FileService(repository, storageService, validationService,
            new SimpleMeterRegistry());
    }

    // ── uploadFile ────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("uploadFile")
    class UploadFile {

        @Test
        @DisplayName("saves metadata and returns UploadResponse on success")
        void uploadFile_success() throws Exception {
            MockMultipartFile file = new MockMultipartFile(
                "file", "photo.jpg", "image/jpeg", "fake-jpeg".getBytes());

            FileMetadata saved = buildMetadata("abc-123", "photo.jpg", FileStatus.AVAILABLE);
            when(validationService.sanitizeFilename("photo.jpg")).thenReturn("photo.jpg");
            when(repository.save(any())).thenReturn(saved);
            when(storageService.store(anyString(), any(), anyString(), anyLong())).thenReturn("key");

            UploadResponse response = fileService.uploadFile(file, "user1", "images");

            assertThat(response).isNotNull();
            assertThat(response.originalFilename()).isEqualTo("photo.jpg");
            verify(validationService).validate(file);
            verify(repository, atLeast(2)).save(any(FileMetadata.class));
        }

        @Test
        @DisplayName("marks file as FAILED when storage throws")
        void uploadFile_storageFailure() throws Exception {
            MockMultipartFile file = new MockMultipartFile(
                "file", "doc.pdf", "application/pdf", "data".getBytes());

            FileMetadata saved = buildMetadata("xyz", "doc.pdf", FileStatus.UPLOADING);
            when(validationService.sanitizeFilename("doc.pdf")).thenReturn("doc.pdf");
            when(repository.save(any())).thenReturn(saved);
            doThrow(new RuntimeException("Disk full"))
                .when(storageService).store(anyString(), any(), anyString(), anyLong());

            assertThatThrownBy(() -> fileService.uploadFile(file, "user1", "docs"))
                .hasMessageContaining("Failed to store file");

            verify(repository, atLeast(2)).save(argThat(m -> m.getStatus() == FileStatus.FAILED));
        }
    }

    // ── deleteFile ────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("deleteFile")
    class DeleteFile {

        @Test
        @DisplayName("marks file DELETED and triggers async physical delete")
        void deleteFile_marksDeleted() {
            FileMetadata meta = buildMetadata("id1", "file.txt", FileStatus.AVAILABLE);
            when(repository.findById("id1")).thenReturn(Optional.of(meta));
            when(repository.save(any())).thenReturn(meta);

            fileService.deleteFile("id1");

            ArgumentCaptor<FileMetadata> captor = ArgumentCaptor.forClass(FileMetadata.class);
            verify(repository).save(captor.capture());
            assertThat(captor.getValue().getStatus()).isEqualTo(FileStatus.DELETED);
        }

        @Test
        @DisplayName("throws FileNotFoundException when file does not exist")
        void deleteFile_notFound() {
            when(repository.findById("missing")).thenReturn(Optional.empty());
            assertThatThrownBy(() -> fileService.deleteFile("missing"))
                .isInstanceOf(FileNotFoundException.class);
        }
    }

    // ── downloadFile ─────────────────────────────────────────────────────────

    @Nested
    @DisplayName("downloadFile")
    class DownloadFile {

        @Test
        @DisplayName("throws FileNotAvailableException when status is UPLOADING")
        void download_notAvailable() {
            FileMetadata meta = buildMetadata("id2", "file.zip", FileStatus.UPLOADING);
            when(repository.findById("id2")).thenReturn(Optional.of(meta));

            assertThatThrownBy(() -> fileService.downloadFile("id2"))
                .isInstanceOf(FileNotAvailableException.class);
        }

        @Test
        @DisplayName("retrieves stream for AVAILABLE file")
        void download_success() throws Exception {
            FileMetadata meta = buildMetadata("id3", "readme.txt", FileStatus.AVAILABLE);
            when(repository.findById("id3")).thenReturn(Optional.of(meta));
            when(storageService.retrieve(meta.getStorageKey()))
                .thenReturn(new ByteArrayInputStream("hello".getBytes()));

            var stream = fileService.downloadFile("id3");
            assertThat(stream).isNotNull();
            assertThat(new String(stream.readAllBytes())).isEqualTo("hello");
        }
    }

    // ── initiateChunkedUpload ─────────────────────────────────────────────────

    @Test
    @DisplayName("initiateChunkedUpload saves UPLOADING record")
    void initiateChunked_savesRecord() {
        FileMetadata saved = buildMetadata("chunk-id", "video.mp4", FileStatus.UPLOADING);
        when(validationService.sanitizeFilename("video.mp4")).thenReturn("video.mp4");
        when(repository.save(any())).thenReturn(saved);

        String fileId = fileService.initiateChunkedUpload("video.mp4", "video/mp4", "u1", "videos");
        assertThat(fileId).isEqualTo("chunk-id");
    }

    // ── getMetadata ───────────────────────────────────────────────────────────

    @Test
    @DisplayName("getMetadata maps entity to DTO")
    void getMetadata_mapsCorrectly() {
        FileMetadata meta = buildMetadata("m1", "report.pdf", FileStatus.AVAILABLE);
        meta.setContentType("application/pdf");
        meta.setSizeBytes(1024L);
        when(repository.findById("m1")).thenReturn(Optional.of(meta));

        var dto = fileService.getMetadata("m1");
        assertThat(dto.id()).isEqualTo("m1");
        assertThat(dto.originalFilename()).isEqualTo("report.pdf");
        assertThat(dto.status()).isEqualTo(FileStatus.AVAILABLE);
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private FileMetadata buildMetadata(String id, String filename, FileStatus status) {
        FileMetadata m = new FileMetadata();
        m.setId(id);
        m.setOriginalFilename(filename);
        m.setStorageKey(id + "_" + filename);
        m.setStatus(status);
        m.setStorageBackend(StorageBackend.LOCAL);
        return m;
    }
}
