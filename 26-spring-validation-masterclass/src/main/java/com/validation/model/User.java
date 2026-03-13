package com.validation.model;

import com.validation.annotation.UniqueEmail;
import com.validation.annotation.ValidPassword;
import com.validation.annotation.ValidPhone;
import com.validation.groups.OnCreate;
import com.validation.groups.OnUpdate;
import jakarta.persistence.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * User entity demonstrating:
 * - Built-in constraints: @NotBlank, @Email, @Size, @Min, @Max, @Past
 * - Custom constraints: @ValidPassword, @ValidPhone, @UniqueEmail
 * - Validation groups: OnCreate vs OnUpdate
 * - @Valid on nested embedded Address
 */
@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "First name is required", groups = {OnCreate.class, OnUpdate.class})
    @Size(min = 2, max = 50, message = "First name must be 2-50 characters",
          groups = {OnCreate.class, OnUpdate.class})
    private String firstName;

    @NotBlank(message = "Last name is required", groups = {OnCreate.class, OnUpdate.class})
    @Size(min = 2, max = 50, message = "Last name must be 2-50 characters",
          groups = {OnCreate.class, OnUpdate.class})
    private String lastName;

    @NotBlank(message = "Email is required", groups = {OnCreate.class, OnUpdate.class})
    @Email(message = "Email must be a valid email address",
           groups = {OnCreate.class, OnUpdate.class})
    @UniqueEmail(groups = OnCreate.class)          // Only checked on create
    @Column(unique = true)
    private String email;

    @NotBlank(message = "Password is required", groups = OnCreate.class)
    @ValidPassword(groups = OnCreate.class)        // Only checked on create
    private String password;

    @ValidPhone
    private String phone;

    @NotNull(message = "Date of birth is required", groups = {OnCreate.class, OnUpdate.class})
    @Past(message = "Date of birth must be in the past",
          groups = {OnCreate.class, OnUpdate.class})
    private LocalDate dateOfBirth;

    @Min(value = 18, message = "Age must be at least 18",
         groups = {OnCreate.class, OnUpdate.class})
    @Max(value = 120, message = "Age must be at most 120",
         groups = {OnCreate.class, OnUpdate.class})
    private Integer age;

    @Valid                           // Triggers nested Address validation
    @Embedded
    private Address address;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column
    private LocalDateTime updatedAt;

    @Column(nullable = false)
    private boolean active = true;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public User() {}

    // ─── Getters & Setters ────────────────────────────────────────────────────

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getFirstName() { return firstName; }
    public void setFirstName(String firstName) { this.firstName = firstName; }

    public String getLastName() { return lastName; }
    public void setLastName(String lastName) { this.lastName = lastName; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public LocalDate getDateOfBirth() { return dateOfBirth; }
    public void setDateOfBirth(LocalDate dateOfBirth) { this.dateOfBirth = dateOfBirth; }

    public Integer getAge() { return age; }
    public void setAge(Integer age) { this.age = age; }

    public Address getAddress() { return address; }
    public void setAddress(Address address) { this.address = address; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
