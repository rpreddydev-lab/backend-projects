package com.i18n;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Spring Boot i18n Masterclass
 *
 * <p>Demonstrates comprehensive internationalization (i18n) support:
 * <ul>
 *   <li>MessageSource with multiple locales: English, French, German, Spanish, Arabic</li>
 *   <li>AcceptHeaderLocaleResolver, CookieLocaleResolver, SessionLocaleResolver</li>
 *   <li>LocaleChangeInterceptor – switch locale via {@code ?lang=} query parameter</li>
 *   <li>Locale-aware validation messages (Hibernate Validator + MessageSource)</li>
 *   <li>MessageFormat pluralization patterns ({0,choice,...})</li>
 *   <li>REST API with locale-aware JSON responses</li>
 *   <li>Thymeleaf templates with #{...} message expressions</li>
 *   <li>RTL language support (Arabic)</li>
 *   <li>Custom fallback locale chain</li>
 *   <li>Currency, number, and date formatting per locale</li>
 * </ul>
 */
@SpringBootApplication
public class SpringI18nApplication {

    public static void main(String[] args) {
        SpringApplication.run(SpringI18nApplication.class, args);
    }
}
