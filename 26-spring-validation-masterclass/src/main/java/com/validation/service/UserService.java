package com.validation.service;

import com.validation.dto.RegistrationRequest;
import com.validation.model.User;
import com.validation.repository.UserRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.util.List;

/**
 * UserService — demonstrates method-level validation with @Validated.
 *
 * @Validated on the class enables AOP-based validation for method parameters.
 * @Valid on a method parameter triggers JSR-380 validation on the parameter object.
 */
@Service
@Validated
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /**
     * Create user from a RegistrationRequest DTO.
     * The DTO itself is validated at the controller level; here we just persist.
     */
    @Transactional
    public User register(RegistrationRequest request) {
        User user = new User();
        user.setFirstName(request.getFirstName());
        user.setLastName(request.getLastName());
        user.setEmail(request.getEmail());
        user.setPassword(request.getPassword()); // In real apps: hash the password
        user.setPhone(request.getPhone());
        user.setDateOfBirth(request.getDateOfBirth());
        user.setAge(request.getAge());
        user.setAddress(request.getAddress());
        return userRepository.save(user);
    }

    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    public User getUserById(@Positive(message = "User ID must be positive") Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + id));
    }

    /**
     * Method-level validation: @NotBlank and @Email on a service method parameter.
     * Validated via AOP when @Validated is on the class.
     */
    public User findByEmail(@NotBlank(message = "Email is required")
                             @Email(message = "Must be a valid email") String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + email));
    }

    @Transactional
    public void deleteUser(@Positive(message = "User ID must be positive") Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + id));
        userRepository.delete(user);
    }
}
