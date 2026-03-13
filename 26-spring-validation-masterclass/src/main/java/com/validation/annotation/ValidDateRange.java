package com.validation.annotation;

import com.validation.validator.DateRangeValidator;
import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

/**
 * Cross-field class-level constraint: validates that startDate is before endDate.
 *
 * Applied at the class level (not field level) because it needs to access
 * multiple fields of the same object.
 *
 * Usage:
 *   @ValidDateRange(startField = "startDate", endField = "endDate")
 *   public class BookingRequest { ... }
 */
@Documented
@Constraint(validatedBy = DateRangeValidator.class)
@Target({ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidDateRange {
    String message() default "End date must be after start date";
    String startField() default "startDate";
    String endField()   default "endDate";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
