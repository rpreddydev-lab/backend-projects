package com.sqladvanced.dto;

import java.math.BigDecimal;

/**
 * Projection interface — Spring Data derives SQL from property names.
 * Used in EmployeeRepository for lightweight employee summaries.
 */
public interface EmployeeSummary {
    Long getId();
    String getFirstName();
    String getLastName();
    String getEmail();
    BigDecimal getSalary();
    String getDepartmentName();
}
