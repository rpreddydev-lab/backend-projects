package com.i18n.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Custom i18n properties bound from {@code i18n.*} in application.yml.
 */
@ConfigurationProperties(prefix = "i18n")
public record I18nProperties(
        @DefaultValue("en") String defaultLocale,
        @DefaultValue("en,fr,de,es,ar") String supportedLocales,
        @DefaultValue("accept-header") String resolverType,
        CookieProperties cookie
) {

    /** Returns the default locale as a {@link Locale} object. */
    public Locale defaultLocaleObject() {
        return Locale.forLanguageTag(defaultLocale);
    }

    /** Returns the list of supported locales. */
    public List<Locale> supportedLocaleList() {
        return Arrays.stream(supportedLocales.split(","))
                .map(String::trim)
                .map(Locale::forLanguageTag)
                .collect(Collectors.toList());
    }

    public record CookieProperties(
            @DefaultValue("APP_LOCALE") String name,
            @DefaultValue("31536000") int maxAge
    ) {}
}
