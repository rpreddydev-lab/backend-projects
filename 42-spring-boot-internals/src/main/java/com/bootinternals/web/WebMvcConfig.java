package com.bootinternals.web;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * WebMvcConfig — registers interceptors and other MVC customisations.
 *
 * INTERVIEW:
 *   WebMvcConfigurer is the extension point for customising Spring MVC without
 *   replacing the default configuration (unlike @EnableWebMvc which disables
 *   all Spring Boot MVC auto-configuration).
 */
@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {

    private final RequestLoggingInterceptor requestLoggingInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(requestLoggingInterceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns("/api/internals/health");
    }
}
