package com.i18n.service;

import com.i18n.dto.FormattingResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FormattingService}.
 */
class FormattingServiceTest {

    private FormattingService formattingService;

    @BeforeEach
    void setUp() {
        formattingService = new FormattingService();
    }

    @Test
    @DisplayName("English locale produces non-blank formatted values")
    void englishFormatting() {
        FormattingResponse response = formattingService.format(Locale.ENGLISH);
        assertThat(response.currency()).isNotBlank();
        assertThat(response.number()).isNotBlank();
        assertThat(response.date()).isNotBlank();
        assertThat(response.percent()).isNotBlank();
        assertThat(response.rtl()).isFalse();
        assertThat(response.languageTag()).startsWith("en");
    }

    @Test
    @DisplayName("French locale uses comma as decimal separator")
    void frenchDecimalSeparator() {
        FormattingResponse response = formattingService.format(Locale.FRENCH);
        // French uses comma for decimals: 9 876 543,21
        assertThat(response.number()).contains(",");
    }

    @Test
    @DisplayName("German locale formats number with period as thousands separator")
    void germanThousandsSeparator() {
        FormattingResponse response = formattingService.format(Locale.GERMAN);
        // German: 9.876.543,21
        assertThat(response.number()).contains(".");
    }

    @Test
    @DisplayName("Arabic locale is detected as RTL")
    void arabicRtl() {
        Locale arabic = Locale.forLanguageTag("ar");
        FormattingResponse response = formattingService.format(arabic);
        assertThat(response.rtl()).isTrue();
    }

    @Test
    @DisplayName("English locale is not RTL")
    void englishNotRtl() {
        FormattingResponse response = formattingService.format(Locale.ENGLISH);
        assertThat(response.rtl()).isFalse();
    }

    @Test
    @DisplayName("Date is formatted in long style for all supported locales")
    void dateFormattedLongStyle() {
        for (String tag : new String[]{"en", "fr", "de", "es", "ar"}) {
            Locale locale = Locale.forLanguageTag(tag);
            FormattingResponse response = formattingService.format(locale);
            // Long-style date always contains the year 2026
            assertThat(response.date())
                    .as("Date for locale %s should contain 2026", tag)
                    .contains("2026");
        }
    }
}
