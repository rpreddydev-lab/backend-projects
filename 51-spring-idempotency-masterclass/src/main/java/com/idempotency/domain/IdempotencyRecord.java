package com.idempotency.domain;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Idempotency record stored in the database.
 *
 * <p>When a client sends a request with an {@code Idempotency-Key} header, we:
 * <ol>
 *   <li>Check if a record with that key already exists.</li>
 *   <li>If yes → return the cached response (same status + body as original).</li>
 *   <li>If no → process the request, store the result, return it.</li>
 * </ol>
 * This ensures exactly-once semantics even when clients retry on timeout.</p>
 */
@Entity
@Table(name = "idempotency_keys",
        indexes = @Index(name = "idx_idempotency_key", columnList = "idempotency_key", unique = true))
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IdempotencyRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * The idempotency key provided by the client (UUID recommended).
     */
    @Column(name = "idempotency_key", nullable = false, unique = true)
    private String idempotencyKey;

    /**
     * HTTP status code of the original response.
     */
    @Column(nullable = false)
    private Integer httpStatus;

    /**
     * JSON body of the original response.
     */
    @Column(columnDefinition = "TEXT")
    private String responseBody;

    /**
     * The resource ID created by the original request (e.g., payment ID).
     */
    private Long resourceId;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /**
     * When this key expires (clients should not reuse keys indefinitely).
     */
    private LocalDateTime expiresAt;

    @PrePersist
    void prePersist() {
        createdAt = LocalDateTime.now();
        if (expiresAt == null) {
            expiresAt = LocalDateTime.now().plusHours(24);
        }
    }
}
