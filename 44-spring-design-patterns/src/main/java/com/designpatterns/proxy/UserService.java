package com.designpatterns.proxy;

/**
 * Proxy pattern (via Spring AOP) — service interface.
 */
public interface UserService {
    String getUser(Long id);
    String createUser(String name, String email);
    void deleteUser(Long id);
}
