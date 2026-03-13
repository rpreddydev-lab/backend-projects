package com.validation.validator;

import com.validation.annotation.UniqueEmail;
import com.validation.repository.UserRepository;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * DB-backed validator: checks the email does not already exist.
 *
 * Spring injects the repository because this validator is a Spring-managed bean
 * when used with Spring Boot's auto-configuration.
 */
public class UniqueEmailValidator implements ConstraintValidator<UniqueEmail, String> {

    @Autowired
    private UserRepository userRepository;

    @Override
    public boolean isValid(String email, ConstraintValidatorContext context) {
        if (email == null || email.isBlank()) return true; // let @NotBlank/@Email handle
        return !userRepository.existsByEmailIgnoreCase(email);
    }
}
