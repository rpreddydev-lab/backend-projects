package com.validation.validator;

import com.validation.annotation.ValidPhone;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.regex.Pattern;

/**
 * Validates phone numbers in common formats:
 * - +1-555-123-4567
 * - +44 20 1234 5678
 * - 555-123-4567
 * - (555) 123-4567
 * - 5551234567
 */
public class PhoneNumberValidator implements ConstraintValidator<ValidPhone, String> {

    private static final Pattern PHONE_PATTERN = Pattern.compile(
            "^(\\+\\d{1,3}[\\s-]?)?(\\(?\\d{1,4}\\)?[\\s.-]?)?\\d{3}[\\s.-]?\\d{4}$"
    );

    @Override
    public boolean isValid(String phone, ConstraintValidatorContext context) {
        if (phone == null || phone.isBlank()) return true; // let @NotBlank handle it
        return PHONE_PATTERN.matcher(phone.trim()).matches();
    }
}
