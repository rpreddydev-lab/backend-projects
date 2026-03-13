package com.i18n.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.support.ReloadableResourceBundleMessageSource;
import org.springframework.util.StringUtils;
import org.springframework.validation.Validator;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.i18n.AcceptHeaderLocaleResolver;
import org.springframework.web.servlet.i18n.CookieLocaleResolver;
import org.springframework.web.servlet.i18n.LocaleChangeInterceptor;
import org.springframework.web.servlet.i18n.SessionLocaleResolver;

import java.time.Duration;
import java.util.List;
import java.util.Locale;

/**
 * Central i18n configuration.
 *
 * <h2>Locale Resolver</h2>
 * The active resolver is controlled by {@code i18n.resolver-type} in application.yml:
 * <ul>
 *   <li>{@code accept-header} (default) – resolves locale from the HTTP
 *       {@code Accept-Language} header <em>and</em> from the {@code ?lang=}
 *       query parameter (handled by the custom {@link ParamAwareAcceptHeaderLocaleResolver})</li>
 *   <li>{@code cookie}  – stores locale in a browser cookie named {@code APP_LOCALE}</li>
 *   <li>{@code session} – stores locale in the HTTP session</li>
 * </ul>
 *
 * <h2>LocaleChangeInterceptor</h2>
 * Any request can override the locale via the {@code ?lang=fr} query parameter.
 * For the cookie/session resolvers this is handled by the standard interceptor.
 * For accept-header mode the custom resolver reads the param directly.
 *
 * <h2>MessageSource</h2>
 * Loads bundles from {@code classpath:/messages/messages*.properties}.
 * Falls back to {@link Locale#ENGLISH} when a specific bundle is missing.
 */
@Configuration
@EnableConfigurationProperties(I18nProperties.class)
public class I18nConfig implements WebMvcConfigurer {

    private final I18nProperties i18nProperties;

    public I18nConfig(I18nProperties i18nProperties) {
        this.i18nProperties = i18nProperties;
    }

    // ── Message source ────────────────────────────────────────────────────────

    /**
     * Main {@link MessageSource} that resolves locale-aware messages from
     * {@code classpath:/messages/messages*.properties}.
     */
    @Bean
    public MessageSource messageSource() {
        ReloadableResourceBundleMessageSource source = new ReloadableResourceBundleMessageSource();
        source.setBasename("classpath:/messages/messages");
        source.setDefaultEncoding("UTF-8");
        source.setDefaultLocale(i18nProperties.defaultLocaleObject());
        source.setFallbackToSystemLocale(false);
        source.setCacheSeconds(3600);
        source.setAlwaysUseMessageFormat(true);
        return source;
    }

    /**
     * Wires the custom {@link MessageSource} into the Bean Validation (Hibernate
     * Validator) engine so that constraint violation messages can use
     * {@code messages*.properties} bundles.
     *
     * <p>Overriding {@link WebMvcConfigurer#getValidator()} is the correct way
     * to register a locale-aware validator with Spring MVC so that {@code @Valid}
     * on {@code @RequestBody} parameters produces locale-translated messages.
     */
    @Override
    public Validator getValidator() {
        LocalValidatorFactoryBean factory = new LocalValidatorFactoryBean();
        factory.setValidationMessageSource(messageSource());
        return factory;
    }

    // ── Locale resolver ───────────────────────────────────────────────────────

    /**
     * Returns the {@link LocaleResolver} selected by {@code i18n.resolver-type}.
     */
    @Bean
    public LocaleResolver localeResolver() {
        List<Locale> supported = i18nProperties.supportedLocaleList();
        Locale defaultLocale   = i18nProperties.defaultLocaleObject();

        return switch (i18nProperties.resolverType().toLowerCase()) {
            case "cookie"  -> buildCookieLocaleResolver(defaultLocale);
            case "session" -> buildSessionLocaleResolver(defaultLocale);
            default        -> buildParamAwareAcceptHeaderLocaleResolver(defaultLocale, supported);
        };
    }

    /**
     * Custom resolver that first checks for a {@code lang} query parameter,
     * then falls back to the {@code Accept-Language} header.
     * This avoids the {@link UnsupportedOperationException} that the standard
     * {@link AcceptHeaderLocaleResolver} throws when
     * {@link LocaleChangeInterceptor} tries to call {@code setLocale}.
     */
    private LocaleResolver buildParamAwareAcceptHeaderLocaleResolver(
            Locale defaultLocale, List<Locale> supported) {

        return new AcceptHeaderLocaleResolver() {
            @Override
            public Locale resolveLocale(HttpServletRequest request) {
                String lang = request.getParameter("lang");
                if (StringUtils.hasText(lang)) {
                    Locale requested = Locale.forLanguageTag(lang);
                    // Only accept supported locales; fall back to default
                    return supported.contains(requested) ? requested : defaultLocale;
                }
                return super.resolveLocale(request);
            }

            /** No-op: param switching is handled inside resolveLocale. */
            @Override
            public void setLocale(HttpServletRequest request,
                                  HttpServletResponse response,
                                  Locale locale) {
                // intentionally ignored – locale is read from the request param
            }
        };
    }

    private CookieLocaleResolver buildCookieLocaleResolver(Locale defaultLocale) {
        CookieLocaleResolver resolver = new CookieLocaleResolver(
                i18nProperties.cookie().name());
        resolver.setDefaultLocale(defaultLocale);
        resolver.setCookieMaxAge(Duration.ofSeconds(i18nProperties.cookie().maxAge()));
        resolver.setCookieHttpOnly(true);
        return resolver;
    }

    private SessionLocaleResolver buildSessionLocaleResolver(Locale defaultLocale) {
        SessionLocaleResolver resolver = new SessionLocaleResolver();
        resolver.setDefaultLocale(defaultLocale);
        return resolver;
    }

    // ── Locale change interceptor ─────────────────────────────────────────────

    /**
     * Intercepts every request and switches the locale when a {@code ?lang=}
     * query parameter is present (e.g. {@code ?lang=fr}).
     *
     * <p>For the cookie/session resolvers this interceptor persists the new
     * locale. For the accept-header resolver (default) the custom
     * {@code resolveLocale} override handles the param, and {@code setLocale}
     * is a no-op, so the interceptor completes without error.
     */
    @Bean
    public LocaleChangeInterceptor localeChangeInterceptor() {
        LocaleChangeInterceptor interceptor = new LocaleChangeInterceptor();
        interceptor.setParamName("lang");
        return interceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(localeChangeInterceptor());
    }
}
