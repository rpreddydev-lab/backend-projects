package com.i18n.dto;

/**
 * Carries locale-formatted currency / number / date / percent values
 * for the Formatting demo page.
 */
public record FormattingResponse(
        String locale,
        String languageTag,
        String currency,
        String number,
        String date,
        String percent,
        boolean rtl
) {}
