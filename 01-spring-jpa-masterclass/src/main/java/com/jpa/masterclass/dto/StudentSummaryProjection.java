package com.jpa.masterclass.dto;

import org.springframework.beans.factory.annotation.Value;

/**
 * ============================================================
 * LESSON: Interface-based Projection
 * ============================================================
 *
 * Spring Data creates a proxy implementing this interface.
 * Only the requested fields are fetched from the DB.
 *
 * Rules:
 *   - Method names match entity field names (getFirstName → firstName)
 *   - Can use @Value with SpEL for computed/combined fields
 *   - No setters — read-only view
 *
 * SQL generated:
 *   SELECT first_name, last_name, email FROM students WHERE active = ?
 *
 * @Value SpEL:
 *   #{target.firstName + ' ' + target.lastName}
 *   → target refers to the underlying entity proxy
 */
public interface StudentSummaryProjection {

    String getFirstName();

    String getLastName();

    String getEmail();

    // SpEL computed field — no separate DB column
    @Value("#{target.firstName + ' ' + target.lastName}")
    String getFullName();
}
