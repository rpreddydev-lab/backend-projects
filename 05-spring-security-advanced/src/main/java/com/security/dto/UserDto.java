package com.security.dto;

import com.security.entity.User;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Set;

public class UserDto {

    public record CreateUserRequest(
            @NotBlank String username,
            @NotBlank @Size(min = 8) String password,
            @Email @NotBlank String email,
            Set<User.Role> roles
    ) {}

    public record UpdateUserRequest(
            @Email String email,
            Set<User.Role> roles,
            Boolean enabled
    ) {}

    public record UserResponse(
            Long id,
            String username,
            String email,
            boolean enabled,
            Set<User.Role> roles
    ) {
        public static UserResponse from(User user) {
            return new UserResponse(user.getId(), user.getUsername(),
                    user.getEmail(), user.isEnabled(), user.getRoles());
        }
    }

    public record TokenRequest(
            @NotBlank String username,
            @NotBlank String password
    ) {}

    public record TokenResponse(
            String accessToken,
            String tokenType,
            long expiresIn
    ) {}
}
