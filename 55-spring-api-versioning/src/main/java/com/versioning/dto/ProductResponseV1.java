package com.versioning.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** API v1 response — minimal: id, name, price only. */
@Getter @NoArgsConstructor @AllArgsConstructor @Builder
public class ProductResponseV1 {
    private Long id;
    private String name;
    private Double price;
}
