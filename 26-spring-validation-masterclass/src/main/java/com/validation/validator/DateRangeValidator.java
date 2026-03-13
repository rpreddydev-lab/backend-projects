package com.validation.validator;

import com.validation.annotation.ValidDateRange;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.springframework.beans.BeanWrapperImpl;

import java.time.LocalDate;

/**
 * Cross-field validator: ensures startDate < endDate.
 *
 * Uses reflection (BeanWrapper) to read field values from the annotated class,
 * avoiding hardcoded field names in the validator.
 */
public class DateRangeValidator implements ConstraintValidator<ValidDateRange, Object> {

    private String startField;
    private String endField;

    @Override
    public void initialize(ValidDateRange annotation) {
        this.startField = annotation.startField();
        this.endField   = annotation.endField();
    }

    @Override
    public boolean isValid(Object obj, ConstraintValidatorContext context) {
        if (obj == null) return true;

        BeanWrapperImpl wrapper = new BeanWrapperImpl(obj);
        Object startValue = wrapper.getPropertyValue(startField);
        Object endValue   = wrapper.getPropertyValue(endField);

        if (startValue == null || endValue == null) return true; // let @NotNull handle

        if (startValue instanceof LocalDate start && endValue instanceof LocalDate end) {
            boolean valid = end.isAfter(start);
            if (!valid) {
                // Attach violation to the endField for a cleaner error response
                context.disableDefaultConstraintViolation();
                context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                        .addPropertyNode(endField)
                        .addConstraintViolation();
            }
            return valid;
        }
        return true;
    }
}
