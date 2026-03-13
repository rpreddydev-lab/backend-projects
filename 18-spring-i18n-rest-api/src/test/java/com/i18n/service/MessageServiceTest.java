package com.i18n.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ReloadableResourceBundleMessageSource;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link MessageService}.
 *
 * <p>Uses a real {@code ReloadableResourceBundleMessageSource} pointing at
 * the actual {@code messages} bundles so that all 5 locales are exercised.
 */
class MessageServiceTest {

    private MessageService messageService;

    @BeforeEach
    void setUp() {
        ReloadableResourceBundleMessageSource source =
                new ReloadableResourceBundleMessageSource();
        source.setBasename("classpath:/messages/messages");
        source.setDefaultEncoding("UTF-8");
        source.setDefaultLocale(Locale.ENGLISH);
        source.setFallbackToSystemLocale(false);
        source.setAlwaysUseMessageFormat(true);
        messageService = new MessageService(source);
    }

    // ── English ───────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("English (en)")
    class EnglishTests {

        @Test
        @DisplayName("greeting.hello resolves to 'Hello'")
        void greetingHello() {
            assertThat(messageService.getMessage("greeting.hello", Locale.ENGLISH))
                    .isEqualTo("Hello");
        }

        @Test
        @DisplayName("greeting.welcome includes the name argument")
        void greetingWelcome() {
            assertThat(messageService.getMessage("greeting.welcome", Locale.ENGLISH, "Alice"))
                    .isEqualTo("Welcome, Alice!");
        }

        @Test
        @DisplayName("product.items pluralizes 0 correctly")
        void itemsZero() {
            assertThat(messageService.getMessage("product.items", Locale.ENGLISH, 0L))
                    .isEqualTo("no items");
        }

        @Test
        @DisplayName("product.items pluralizes 1 correctly")
        void itemsOne() {
            assertThat(messageService.getMessage("product.items", Locale.ENGLISH, 1L))
                    .isEqualTo("1 item");
        }

        @Test
        @DisplayName("product.items pluralizes many correctly")
        void itemsMany() {
            assertThat(messageService.getMessage("product.items", Locale.ENGLISH, 5L))
                    .isEqualTo("5 items");
        }
    }

    // ── French ────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("French (fr)")
    class FrenchTests {

        private static final Locale FR = Locale.FRENCH;

        @Test
        @DisplayName("greeting.hello resolves to 'Bonjour'")
        void greetingHello() {
            assertThat(messageService.getMessage("greeting.hello", FR))
                    .isEqualTo("Bonjour");
        }

        @Test
        @DisplayName("product.items pluralizes 1 in French")
        void itemsOne() {
            assertThat(messageService.getMessage("product.items", FR, 1L))
                    .isEqualTo("1 article");
        }
    }

    // ── German ────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("German (de)")
    class GermanTests {

        private static final Locale DE = Locale.GERMAN;

        @Test
        @DisplayName("greeting.hello resolves to 'Hallo'")
        void greetingHello() {
            assertThat(messageService.getMessage("greeting.hello", DE))
                    .isEqualTo("Hallo");
        }

        @Test
        @DisplayName("product.items pluralizes 0 in German")
        void itemsZero() {
            assertThat(messageService.getMessage("product.items", DE, 0L))
                    .isEqualTo("keine Artikel");
        }
    }

    // ── Spanish ───────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("Spanish (es)")
    class SpanishTests {

        private static final Locale ES = Locale.forLanguageTag("es");

        @Test
        @DisplayName("greeting.hello resolves to 'Hola'")
        void greetingHello() {
            assertThat(messageService.getMessage("greeting.hello", ES))
                    .isEqualTo("Hola");
        }
    }

    // ── Arabic ────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("Arabic (ar)")
    class ArabicTests {

        private static final Locale AR = Locale.forLanguageTag("ar");

        @Test
        @DisplayName("greeting.hello resolves to Arabic text")
        void greetingHello() {
            String result = messageService.getMessage("greeting.hello", AR);
            assertThat(result).isNotBlank();
            // Ensure it's not falling back to English
            assertThat(result).isNotEqualTo("Hello");
        }
    }

    // ── Missing key ───────────────────────────────────────────────────────────

    @Test
    @DisplayName("Unknown key returns the key itself as fallback")
    void unknownKeyFallback() {
        assertThat(messageService.getMessage("some.nonexistent.key", Locale.ENGLISH))
                .isEqualTo("some.nonexistent.key");
    }
}
