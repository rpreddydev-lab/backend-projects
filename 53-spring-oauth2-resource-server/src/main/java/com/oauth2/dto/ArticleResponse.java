package com.oauth2.dto;

import lombok.*;
import java.time.LocalDateTime;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ArticleResponse {
    private Long id;
    private String title;
    private String content;
    private String authorId;
    private LocalDateTime createdAt;
}
