package com.security.service;

import com.security.dto.UserDto.CreateUserRequest;
import com.security.dto.UserDto.UpdateUserRequest;
import com.security.dto.UserDto.UserResponse;
import com.security.entity.User;
import com.security.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public List<UserResponse> findAll() {
        return userRepository.findAll().stream().map(UserResponse::from).toList();
    }

    public UserResponse findById(Long id) {
        return UserResponse.from(userRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("User not found: " + id)));
    }

    public UserResponse findByUsername(String username) {
        return UserResponse.from(userRepository.findByUsername(username)
                .orElseThrow(() -> new NoSuchElementException("User not found: " + username)));
    }

    @Transactional
    public UserResponse create(CreateUserRequest req) {
        if (userRepository.existsByUsername(req.username())) {
            throw new IllegalArgumentException("Username already taken: " + req.username());
        }
        if (userRepository.existsByEmail(req.email())) {
            throw new IllegalArgumentException("Email already registered: " + req.email());
        }
        User user = new User(req.username(),
                passwordEncoder.encode(req.password()),
                req.email(),
                req.roles() != null ? req.roles() : Set.of(User.Role.ROLE_USER));
        return UserResponse.from(userRepository.save(user));
    }

    @Transactional
    public UserResponse update(Long id, UpdateUserRequest req) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("User not found: " + id));
        if (req.email() != null) user.setEmail(req.email());
        if (req.roles() != null) user.setRoles(req.roles());
        if (req.enabled() != null) user.setEnabled(req.enabled());
        return UserResponse.from(userRepository.save(user));
    }

    @Transactional
    public void delete(Long id) {
        if (!userRepository.existsById(id)) {
            throw new NoSuchElementException("User not found: " + id);
        }
        userRepository.deleteById(id);
    }
}
