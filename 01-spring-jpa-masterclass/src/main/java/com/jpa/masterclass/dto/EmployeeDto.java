package com.jpa.masterclass.dto;

import java.math.BigDecimal;

/**
 * ============================================================
 * LESSON: Class-based Projection (DTO Constructor Query)
 * ============================================================
 *
 * Used in JPQL with:
 *   SELECT new com.jpa.masterclass.dto.EmployeeDto(e.firstName, e.lastName, e.email, e.salary)
 *   FROM Employee e ...
 *
 * Rules:
 *   - Needs an ALL-ARGS constructor matching the query fields exactly
 *   - JPA calls this constructor to build each result row
 *   - Only fetches the specified columns — efficient!
 *   - Unlike interface projections, this is a real object (not a proxy)
 */
public record EmployeeDto(
    String firstName,
    String lastName,
    String email,
    BigDecimal salary
) {}
