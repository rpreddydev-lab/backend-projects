package com.graphql.dto;

import com.graphql.entity.Book;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.List;

public class BookDto {
    public record CreateAuthorInput(
            @NotBlank String name,
            @NotBlank String email,
            String bio
    ) {}

    public record UpdateAuthorInput(
            String name,
            String email,
            String bio
    ) {}

    public record CreateBookInput(
            @NotBlank String title,
            @NotNull Book.Genre genre,
            @NotNull Long authorId,
            LocalDate publishedDate,
            Integer pages,
            Double rating
    ) {}

    public record UpdateBookInput(
            String title,
            Book.Genre genre,
            LocalDate publishedDate,
            Integer pages,
            Double rating
    ) {}

    public record CreatePostInput(
            @NotBlank String title,
            @NotBlank String content,
            @NotNull Long authorId
    ) {}

    public record BookFilter(
            Book.Genre genre,
            Long authorId,
            Double minRating
    ) {}

    // Mutation result payloads
    public record UserError(String message, String code, List<String> field) {}
}
