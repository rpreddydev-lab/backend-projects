package com.sqladvanced.dto;

import java.math.BigDecimal;

/**
 * Class-based DTO for window function results (RANK, salary).
 */
public record EmployeeRankDto(
        Long id,
        String fullName,
        String department,
        BigDecimal salary,
        Long salaryRank,
        Long denseRank,
        BigDecimal avgSalaryInDept
) {}
