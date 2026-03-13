package com.sqladvanced.dto;

import java.math.BigDecimal;

/**
 * DTO projection for department salary summary (used with @SqlResultSetMapping).
 */
public record DepartmentSalaryDto(
        Long id,
        String name,
        BigDecimal budget,
        BigDecimal totalSalary,
        Long headcount
) {}
