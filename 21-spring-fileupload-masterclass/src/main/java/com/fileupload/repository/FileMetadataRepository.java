package com.fileupload.repository;

import com.fileupload.domain.FileMetadata;
import com.fileupload.domain.FileStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA repository for {@link FileMetadata}.
 *
 * <p>Demonstrates:
 * <ul>
 *   <li>Derived query methods</li>
 *   <li>JPQL queries with @Query</li>
 *   <li>Bulk update via @Modifying</li>
 *   <li>Pagination with Pageable</li>
 * </ul>
 */
public interface FileMetadataRepository extends JpaRepository<FileMetadata, String> {

    // ── Lookup queries ─────────────────────────────────────────────────────

    Optional<FileMetadata> findByStorageKey(String storageKey);

    Page<FileMetadata> findByOwnerId(String ownerId, Pageable pageable);

    Page<FileMetadata> findByOwnerIdAndStatus(String ownerId, FileStatus status, Pageable pageable);

    Page<FileMetadata> findByCategory(String category, Pageable pageable);

    List<FileMetadata> findByChecksumSha256(String checksum);

    // ── Status queries ─────────────────────────────────────────────────────

    @Query("SELECT f FROM FileMetadata f WHERE f.status = :status")
    Page<FileMetadata> findByStatus(@Param("status") FileStatus status, Pageable pageable);

    @Query("SELECT f FROM FileMetadata f WHERE f.status NOT IN ('DELETED') ORDER BY f.createdAt DESC")
    Page<FileMetadata> findAllActive(Pageable pageable);

    // ── Cleanup queries ────────────────────────────────────────────────────

    /** Files that have passed their expiry date and are still accessible. */
    @Query("SELECT f FROM FileMetadata f WHERE f.expiresAt IS NOT NULL AND f.expiresAt < :now AND f.status NOT IN ('DELETED')")
    List<FileMetadata> findExpired(@Param("now") Instant now);

    /** Files stuck in UPLOADING state for longer than the stale threshold. */
    @Query("SELECT f FROM FileMetadata f WHERE f.status = 'UPLOADING' AND f.createdAt < :threshold")
    List<FileMetadata> findStaleUploads(@Param("threshold") Instant threshold);

    // ── Bulk update ────────────────────────────────────────────────────────

    @Modifying
    @Query("UPDATE FileMetadata f SET f.status = 'DELETED', f.updatedAt = :now WHERE f.id IN :ids")
    int softDeleteByIds(@Param("ids") List<String> ids, @Param("now") Instant now);

    @Modifying
    @Query("UPDATE FileMetadata f SET f.downloadCount = f.downloadCount + 1, f.updatedAt = :now WHERE f.id = :id")
    void incrementDownloadCount(@Param("id") String id, @Param("now") Instant now);

    // ── Stats queries ──────────────────────────────────────────────────────

    @Query("SELECT COALESCE(SUM(f.sizeBytes), 0) FROM FileMetadata f WHERE f.ownerId = :ownerId AND f.status NOT IN ('DELETED')")
    long sumSizeByOwner(@Param("ownerId") String ownerId);

    @Query("SELECT COUNT(f) FROM FileMetadata f WHERE f.status = 'AVAILABLE'")
    long countAvailableFiles();
}
