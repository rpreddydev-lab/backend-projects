package com.security.config;

import com.security.entity.User;
import com.security.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Set;

@Configuration
@Profile("!test")
public class DataInitializer {

    @Bean
    CommandLineRunner seedUsers(UserRepository userRepository, PasswordEncoder encoder) {
        return args -> {
            if (userRepository.count() > 0) return;

            userRepository.save(new User("alice", encoder.encode("password123"),
                    "alice@example.com", Set.of(User.Role.ROLE_USER)));
            userRepository.save(new User("bob", encoder.encode("password123"),
                    "bob@example.com", Set.of(User.Role.ROLE_MODERATOR)));
            userRepository.save(new User("admin", encoder.encode("admin123"),
                    "admin@example.com", Set.of(User.Role.ROLE_ADMIN)));
        };
    }
}
