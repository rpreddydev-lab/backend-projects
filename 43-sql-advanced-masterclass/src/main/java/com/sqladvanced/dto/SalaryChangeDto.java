package com.sqladvanced.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * DTO for LAG/LEAD salary change history.
 */
public record SalaryChangeDto(
        Long employeeId,
        String fullName,
        BigDecimal currentSalary,
        BigDecimal previousSalary,
        BigDecimal nextSalary,
        BigDecimal changeAmount,
        LocalDate effectiveDate
) {}
