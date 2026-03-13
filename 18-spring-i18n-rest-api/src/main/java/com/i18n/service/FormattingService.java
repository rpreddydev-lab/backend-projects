package com.i18n.service;

import com.i18n.dto.FormattingResponse;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Currency;
import java.util.Locale;
import java.util.Set;

/**
 * Demonstrates locale-aware formatting of currency, numbers, dates, and
 * percentages.
 *
 * <p>Right-to-left (RTL) languages are detected by checking for the Arabic
 * language tag family.
 */
@Service
public class FormattingService {

    /** Locales that use right-to-left text direction. */
    private static final Set<String> RTL_LANGUAGES = Set.of("ar", "he", "fa", "ur");

    private static final BigDecimal SAMPLE_CURRENCY = new BigDecimal("1234567.89");
    private static final BigDecimal SAMPLE_NUMBER   = new BigDecimal("9876543.21");
    private static final double     SAMPLE_PERCENT  = 0.755;
    private static final LocalDate  SAMPLE_DATE     = LocalDate.of(2026, 3, 12);

    /**
     * Builds a {@link FormattingResponse} with all sample values formatted
     * according to {@code locale}.
     */
    public FormattingResponse format(Locale locale) {
        return new FormattingResponse(
                locale.getDisplayName(locale),
                locale.toLanguageTag(),
                formatCurrency(locale),
                formatNumber(locale),
                formatDate(locale),
                formatPercent(locale),
                isRtl(locale)
        );
    }

    // ── Formatting helpers ────────────────────────────────────────────────────

    private String formatCurrency(Locale locale) {
        try {
            NumberFormat fmt = NumberFormat.getCurrencyInstance(locale);
            // Ensure the locale has a supported currency; fall back to USD if not
            Currency.getInstance(locale);
            return fmt.format(SAMPLE_CURRENCY);
        } catch (Exception e) {
            NumberFormat fmt = NumberFormat.getCurrencyInstance(Locale.US);
            return fmt.format(SAMPLE_CURRENCY);
        }
    }

    private String formatNumber(Locale locale) {
        return NumberFormat.getNumberInstance(locale).format(SAMPLE_NUMBER);
    }

    private String formatDate(Locale locale) {
        return SAMPLE_DATE.format(
                DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale));
    }

    private String formatPercent(Locale locale) {
        return NumberFormat.getPercentInstance(locale).format(SAMPLE_PERCENT);
    }

    private boolean isRtl(Locale locale) {
        return RTL_LANGUAGES.contains(locale.getLanguage());
    }
}
