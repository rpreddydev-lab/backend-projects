package com.validation.controller;

import com.validation.dto.RegistrationRequest;
import com.validation.model.User;
import com.validation.service.UserService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * UserController — demonstrates:
 * 1. @Valid on @RequestBody → triggers MethodArgumentNotValidException
 * 2. @Validated on class → enables constraint annotations on @PathVariable
 * 3. Programmatic group usage via @Validated(RegistrationSequence.class)
 */
@RestController
@RequestMapping("/api/users")
@Validated      // enables method-level constraint validation (e.g. @Positive on path var)
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    /**
     * POST /api/users/register
     * Uses @Valid — triggers full bean validation on RegistrationRequest.
     * Includes @PasswordMatch cross-field and @UniqueEmail DB check.
     */
    @PostMapping("/register")
    public ResponseEntity<User> register(@Valid @RequestBody RegistrationRequest request) {
        User user = userService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(user);
    }

    @GetMapping
    public List<User> getAllUsers() {
        return userService.getAllUsers();
    }

    /**
     * @Positive constraint validated via @Validated on the class.
     * If id <= 0, throws ConstraintViolationException.
     */
    @GetMapping("/{id}")
    public User getUserById(@PathVariable @Positive(message = "User ID must be positive") Long id) {
        return userService.getUserById(id);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteUser(
            @PathVariable @Positive(message = "User ID must be positive") Long id) {
        userService.deleteUser(id);
        return ResponseEntity.noContent().build();
    }
}
