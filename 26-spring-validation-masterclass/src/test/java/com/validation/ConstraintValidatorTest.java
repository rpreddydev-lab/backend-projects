package com.validation;

import com.validation.annotation.ValidPassword;
import com.validation.annotation.ValidPhone;
import com.validation.dto.RegistrationRequest;
import com.validation.model.Address;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for custom ConstraintValidators — no Spring context needed.
 * Uses the vanilla Jakarta Validation API directly.
 */
class ConstraintValidatorTest {

    private static Validator validator;

    @BeforeAll
    static void setup() {
        ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    // ─── @ValidPassword ───────────────────────────────────────────────────────

    @Test
    void password_valid_complexPassword_passes() {
        var holder = new PasswordHolder("SecureP@ss1");
        Set<ConstraintViolation<PasswordHolder>> violations = validator.validate(holder);
        assertThat(violations).isEmpty();
    }

    @Test
    void password_tooShort_fails() {
        var holder = new PasswordHolder("Ab1@");
        Set<ConstraintViolation<PasswordHolder>> violations = validator.validate(holder);
        assertThat(violations).hasSize(1);
    }

    @Test
    void password_noUppercase_fails() {
        var holder = new PasswordHolder("securepass1@");
        assertThat(validator.validate(holder)).isNotEmpty();
    }

    @Test
    void password_noSpecialChar_fails() {
        var holder = new PasswordHolder("SecurePass1");
        assertThat(validator.validate(holder)).isNotEmpty();
    }

    @Test
    void password_null_passes() {
        // Null is handled by @NotNull — validator itself allows null
        var holder = new PasswordHolder(null);
        assertThat(validator.validate(holder)).isEmpty();
    }

    // ─── @ValidPhone ──────────────────────────────────────────────────────────

    @Test
    void phone_valid_e164_passes() {
        var holder = new PhoneHolder("+1-555-123-4567");
        assertThat(validator.validate(holder)).isEmpty();
    }

    @Test
    void phone_valid_localFormat_passes() {
        var holder = new PhoneHolder("555-123-4567");
        assertThat(validator.validate(holder)).isEmpty();
    }

    @Test
    void phone_invalid_fails() {
        var holder = new PhoneHolder("not-a-phone");
        assertThat(validator.validate(holder)).isNotEmpty();
    }

    @Test
    void phone_null_passes() {
        var holder = new PhoneHolder(null);
        assertThat(validator.validate(holder)).isEmpty();
    }

    // ─── Address nested validation ────────────────────────────────────────────

    @Test
    void address_invalidZip_fails() {
        Address addr = new Address("123 Main St", "Springfield", "IL", "BADZIP", "US");
        Set<ConstraintViolation<Address>> violations = validator.validate(addr);
        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("zipCode"));
    }

    @Test
    void address_valid_passes() {
        Address addr = new Address("123 Main St", "Springfield", "IL", "62701", "US");
        assertThat(validator.validate(addr)).isEmpty();
    }

    @Test
    void address_stateWrongLength_fails() {
        Address addr = new Address("123 Main St", "Springfield", "Illinois", "62701", "US");
        Set<ConstraintViolation<Address>> violations = validator.validate(addr);
        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("state"));
    }

    // ─── Holder classes for unit testing annotations without full DTOs ─────────

    static class PasswordHolder {
        @ValidPassword
        private final String password;
        PasswordHolder(String password) { this.password = password; }
        public String getPassword() { return password; }
    }

    static class PhoneHolder {
        @ValidPhone
        private final String phone;
        PhoneHolder(String phone) { this.phone = phone; }
        public String getPhone() { return phone; }
    }
}
