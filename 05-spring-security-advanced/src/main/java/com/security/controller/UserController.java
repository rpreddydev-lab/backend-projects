package com.security.controller;

import com.security.dto.UserDto.CreateUserRequest;
import com.security.dto.UserDto.UpdateUserRequest;
import com.security.dto.UserDto.UserResponse;
import com.security.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * User management REST controller.
 *
 * Demonstrates method-level security with @PreAuthorize:
 * - GET /api/users        → any authenticated user (ROLE_USER and above)
 * - GET /api/users/{id}   → user can only see themselves, admins see all
 * - POST /api/users       → ROLE_ADMIN only
 * - PUT /api/users/{id}   → ROLE_ADMIN or same user
 * - DELETE /api/users/{id}→ ROLE_ADMIN only
 */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    @PreAuthorize("hasRole('USER')")  // ROLE_USER, ROLE_MODERATOR, ROLE_ADMIN all pass (hierarchy)
    public List<UserResponse> getAllUsers() {
        return userService.findAll();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN') or authentication.name == @userService.findById(#id).username()")
    public UserResponse getUserById(@PathVariable Long id) {
        return userService.findById(id);
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public UserResponse getMe(org.springframework.security.core.Authentication authentication) {
        return userService.findByUsername(authentication.getName());
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UserResponse> createUser(@Valid @RequestBody CreateUserRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(userService.create(req));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse updateUser(@PathVariable Long id,
                                   @Valid @RequestBody UpdateUserRequest req) {
        return userService.update(id, req);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteUser(@PathVariable Long id) {
        userService.delete(id);
    }
}
