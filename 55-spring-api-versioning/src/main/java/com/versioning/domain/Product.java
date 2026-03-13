package com.versioning.domain;

import jakarta.persistence.*;
import lombok.*;

/**
 * Product entity.
 * Fields accumulate across API versions:
 * v1: id, name, price
 * v2: + category
 * v3: + description, tags
 */
@Entity
@Table(name = "products")
@Getter @NoArgsConstructor @AllArgsConstructor @Builder
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private Double price;

    @Column
    private String category;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column
    private String tags;  // comma-separated
}
