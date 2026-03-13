package com.versioning.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

/** API v3 response — adds description and tags list. */
@Getter @NoArgsConstructor @AllArgsConstructor @Builder
public class ProductResponseV3 {
    private Long id;
    private String name;
    private Double price;
    private String category;
    private String description;
    private List<String> tags;
}
