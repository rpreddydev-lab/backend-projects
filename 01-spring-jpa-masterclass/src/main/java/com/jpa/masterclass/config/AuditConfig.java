package com.jpa.masterclass.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;

import java.util.Optional;

/**
 * ============================================================
 * LESSON: AuditorAware — Who is making changes?
 * ============================================================
 *
 * Spring Data calls this bean to get the "current user" for
 * @CreatedBy and @LastModifiedBy fields.
 *
 * In a real app, you'd pull this from Spring Security:
 *   SecurityContextHolder.getContext().getAuthentication().getName()
 *
 * Here we return a hardcoded value for simplicity.
 */
@Configuration
public class AuditConfig {

    @Bean
    public AuditorAware<String> auditorAware() {
        // In production: integrate with Spring Security
        return () -> Optional.of("system-user");
    }
}
