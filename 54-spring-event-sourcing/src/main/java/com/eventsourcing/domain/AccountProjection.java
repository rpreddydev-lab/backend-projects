package com.eventsourcing.domain;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

/**
 * Read-model / projection of an Account for fast queries.
 * Updated synchronously after every command for simplicity
 * (in production, projections can be updated asynchronously).
 */
@Entity
@Table(name = "account_projections")
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AccountProjection {

    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "owner_name", nullable = false)
    private String ownerName;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal balance;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private AccountStatus status;

    @Column(nullable = false)
    private long version;
}
