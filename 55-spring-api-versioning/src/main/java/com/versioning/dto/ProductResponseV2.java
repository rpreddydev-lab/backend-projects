package com.versioning.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** API v2 response — adds category field. */
@Getter @NoArgsConstructor @AllArgsConstructor @Builder
public class ProductResponseV2 {
    private Long id;
    private String name;
    private Double price;
    private String category;
}
