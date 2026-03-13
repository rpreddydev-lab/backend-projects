package com.validation.dto;

import com.validation.annotation.PasswordMatch;
import com.validation.annotation.UniqueEmail;
import com.validation.annotation.ValidPassword;
import com.validation.annotation.ValidPhone;
import com.validation.groups.OnCreate;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.LocalDate;

/**
 * Registration DTO — demonstrates:
 * 1. @PasswordMatch (cross-field class-level constraint)
 * 2. @UniqueEmail (DB-backed group constraint for OnCreate only)
 * 3. @Valid on nested Address
 * 4. confirmPassword cross-field
 */
@PasswordMatch
public class RegistrationRequest {

    @NotBlank(message = "First name is required")
    @Size(min = 2, max = 50, message = "First name must be 2-50 characters")
    private String firstName;

    @NotBlank(message = "Last name is required")
    @Size(min = 2, max = 50, message = "Last name must be 2-50 characters")
    private String lastName;

    @NotBlank(message = "Email is required")
    @Email(message = "Email must be a valid email address")
    @UniqueEmail
    private String email;

    @NotBlank(message = "Password is required")
    @ValidPassword
    private String password;

    @NotBlank(message = "Confirm password is required")
    private String confirmPassword;

    @ValidPhone
    private String phone;

    @NotNull(message = "Date of birth is required")
    @Past(message = "Date of birth must be in the past")
    private LocalDate dateOfBirth;

    @Min(value = 18, message = "Must be at least 18 years old")
    @Max(value = 120, message = "Age seems unrealistic")
    private Integer age;

    @Valid
    @NotNull(message = "Address is required")
    private com.validation.model.Address address;

    // ─── Getters & Setters ────────────────────────────────────────────────────

    public String getFirstName() { return firstName; }
    public void setFirstName(String firstName) { this.firstName = firstName; }

    public String getLastName() { return lastName; }
    public void setLastName(String lastName) { this.lastName = lastName; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public String getConfirmPassword() { return confirmPassword; }
    public void setConfirmPassword(String confirmPassword) { this.confirmPassword = confirmPassword; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public LocalDate getDateOfBirth() { return dateOfBirth; }
    public void setDateOfBirth(LocalDate dateOfBirth) { this.dateOfBirth = dateOfBirth; }

    public Integer getAge() { return age; }
    public void setAge(Integer age) { this.age = age; }

    public com.validation.model.Address getAddress() { return address; }
    public void setAddress(com.validation.model.Address address) { this.address = address; }
}
