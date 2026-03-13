package com.i18n.controller;

import com.i18n.dto.ApiResponse;
import com.i18n.dto.FormattingResponse;
import com.i18n.service.FormattingService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Locale;

/**
 * REST API that returns locale-aware formatted values for currency, numbers,
 * dates, and percentages.
 *
 * <pre>
 * GET /api/formatting                        → formatting for current locale
 * GET /api/formatting?lang=de                → German formatting
 * GET /api/formatting?lang=ar                → Arabic / RTL formatting
 * </pre>
 */
@RestController
@RequestMapping("/api/formatting")
public class FormattingController {

    private final FormattingService formattingService;

    public FormattingController(FormattingService formattingService) {
        this.formattingService = formattingService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<FormattingResponse>> format(Locale locale) {
        FormattingResponse response = formattingService.format(locale);
        return ResponseEntity.ok(ApiResponse.ok(response, locale.toLanguageTag()));
    }
}
