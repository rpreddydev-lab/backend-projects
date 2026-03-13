package com.oauth2.domain;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "articles")
@Getter @NoArgsConstructor @AllArgsConstructor @Builder
public class Article {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String content;

    /** Author is the 'sub' claim from the JWT. */
    @Column(nullable = false)
    private String authorId;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // Targeted setters — authorId and createdAt are immutable after creation
    public void setTitle(String title) { this.title = title; }
    public void setContent(String content) { this.content = content; }

    @PrePersist
    void prePersist() { createdAt = LocalDateTime.now(); }
}
