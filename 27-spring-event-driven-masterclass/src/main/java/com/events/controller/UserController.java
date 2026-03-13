package com.events.controller;

import com.events.dto.RegisterUserRequest;
import com.events.service.UserService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * UserController — REST façade over UserService.
 *
 * POST /api/users/register → UserRegisteredEvent (POJO / PayloadApplicationEvent)
 */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(@RequestBody RegisterUserRequest request) {
        Map<String, Object> result = userService.register(request);
        return ResponseEntity.status(201).body(result);
    }

    @GetMapping
    public Map<?, ?> getAllUsers() {
        return userService.getAllUsers();
    }
}
