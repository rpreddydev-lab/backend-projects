package com.security.controller;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.stream.Collectors;

/**
 * Public controller to inspect the current token/authentication.
 * Useful for debugging — shows what principal and authorities are resolved.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthInfoController {

    @GetMapping("/me")
    public Map<String, Object> tokenInfo(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return Map.of("authenticated", false);
        }
        return Map.of(
                "authenticated", true,
                "principal", authentication.getName(),
                "authorities", authentication.getAuthorities().stream()
                        .map(GrantedAuthority::getAuthority)
                        .collect(Collectors.toList()),
                "credentialType", authentication.getClass().getSimpleName()
        );
    }
}
