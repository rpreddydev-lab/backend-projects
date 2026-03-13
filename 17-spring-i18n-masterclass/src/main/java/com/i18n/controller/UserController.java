package com.i18n.controller;

import com.i18n.dto.ApiResponse;
import com.i18n.dto.UserDto;
import com.i18n.service.MessageService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * REST API for users – showcases locale-aware welcome messages and
 * Bean Validation with locale-translated constraint violations.
 *
 * <pre>
 * GET  /api/users          → list all users
 * GET  /api/users/{id}     → get user; response includes locale-aware welcome
 * POST /api/users          → create user (validates body, returns locale error)
 * </pre>
 */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final MessageService messageService;

    private final Map<Long, UserDto> store  = new ConcurrentHashMap<>();
    private final AtomicLong         idGen  = new AtomicLong(1);

    public UserController(MessageService messageService) {
        this.messageService = messageService;
        // Seed demo users
        store.put(idGen.getAndIncrement(), new UserDto("Alice", "Smith",
                "alice@example.com", 30));
        store.put(idGen.getAndIncrement(), new UserDto("Bob", "Jones",
                "bob@example.com", 25));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<UserDto>>> listAll(Locale locale) {
        return ResponseEntity.ok(
                ApiResponse.ok(new ArrayList<>(store.values()), locale.toLanguageTag()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getById(
            @PathVariable long id, Locale locale) {

        UserDto user = store.get(id);
        if (user == null) {
            String msg = messageService.getMessage("error.notFound", locale,
                    "User#" + id);
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(msg, locale.toLanguageTag()));
        }

        String welcome = messageService.getMessage(
                "user.welcome", locale, user.firstName(), user.lastName());

        Map<String, Object> body = Map.of(
                "user",    user,
                "welcome", welcome
        );
        return ResponseEntity.ok(ApiResponse.ok(body, locale.toLanguageTag()));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<UserDto>> create(
            @Valid @RequestBody UserDto dto, Locale locale) {

        long id = idGen.getAndIncrement();
        store.put(id, dto);
        String msg = messageService.getMessage("success.created", locale, "User");
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(dto, msg, locale.toLanguageTag()));
    }
}
