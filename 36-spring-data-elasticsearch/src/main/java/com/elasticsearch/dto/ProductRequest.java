package com.elasticsearch.dto;

import java.time.LocalDate;
import java.util.List;

/** Request DTO for creating / updating a Product. */
public record ProductRequest(
        String name,
        String description,
        String category,
        Double price,
        Integer stock,
        List<String> tags,
        Boolean available,
        LocalDate createdDate,
        Double rating
) {}
