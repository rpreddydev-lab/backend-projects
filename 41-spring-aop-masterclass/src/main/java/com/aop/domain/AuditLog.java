package com.aop.domain;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Audit log record — written by AuditAspect for every @Auditable method call.
 */
@Entity
@Table(name = "audit_log")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String action;          // method name, e.g. "createOrder"

    @Column(name = "target_class", nullable = false)
    private String targetClass;     // e.g. "OrderService"

    @Column(name = "performed_by")
    private String performedBy;     // user principal or "SYSTEM"

    @Column(columnDefinition = "TEXT")
    private String arguments;       // JSON string of arguments

    @Column(name = "return_value", columnDefinition = "TEXT")
    private String returnValue;     // JSON string of return value

    @Column(name = "execution_time_ms")
    private Long executionTimeMs;

    @Column
    private boolean success = true;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
