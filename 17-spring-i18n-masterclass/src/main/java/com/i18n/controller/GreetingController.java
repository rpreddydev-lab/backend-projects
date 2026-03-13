package com.i18n.controller;

import com.i18n.dto.ApiResponse;
import com.i18n.service.MessageService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Locale;
import java.util.Map;

/**
 * REST API demonstrating locale-aware greetings.
 *
 * <p>The locale is resolved by the configured {@code LocaleResolver}
 * (accept-header / cookie / session) and can be overridden with
 * {@code ?lang=} on any request.
 *
 * <pre>
 * GET /api/greeting            → "Hello" in the request's locale
 * GET /api/greeting/welcome?name=Alice   → "Welcome, Alice!" in locale
 * GET /api/greeting/welcome?name=Alice&amp;lang=fr  → French greeting
 * GET /api/greeting/time-of-day?name=Bob → greeting by time-of-day
 * </pre>
 */
@RestController
@RequestMapping("/api/greeting")
public class GreetingController {

    private final MessageService messageService;

    public GreetingController(MessageService messageService) {
        this.messageService = messageService;
    }

    /** Returns a simple locale-aware "Hello". */
    @GetMapping
    public ResponseEntity<ApiResponse<Map<String, String>>> hello(Locale locale) {
        String hello = messageService.getMessage("greeting.hello", locale);
        return ResponseEntity.ok(ApiResponse.ok(
                Map.of("message", hello),
                locale.toLanguageTag()
        ));
    }

    /**
     * Returns a personalised welcome message in the resolved locale.
     *
     * @param name the person to greet
     */
    @GetMapping("/welcome")
    public ResponseEntity<ApiResponse<Map<String, String>>> welcome(
            @RequestParam(defaultValue = "World") String name,
            Locale locale) {

        String welcome = messageService.getMessage("greeting.welcome", locale, name);
        return ResponseEntity.ok(ApiResponse.ok(
                Map.of("message", welcome, "name", name),
                locale.toLanguageTag()
        ));
    }

    /**
     * Returns a time-of-day greeting (morning / afternoon / evening) in the
     * resolved locale.
     *
     * @param name the person to greet
     * @param hour the current hour in 24-h format (0-23); defaults to 9
     */
    @GetMapping("/time-of-day")
    public ResponseEntity<ApiResponse<Map<String, String>>> timeOfDay(
            @RequestParam(defaultValue = "World") String name,
            @RequestParam(defaultValue = "9")    int  hour,
            Locale locale) {

        String key = switch (hour / 6) {   // 0-5=night(morning), 6-11=morning, 12-17=afternoon, 18-23=evening
            case 0, 1 -> "greeting.morning";
            case 2    -> "greeting.afternoon";
            default   -> "greeting.evening";
        };

        String greeting = messageService.getMessage(key, locale, name);
        return ResponseEntity.ok(ApiResponse.ok(
                Map.of("message", greeting, "name", name, "hour", String.valueOf(hour)),
                locale.toLanguageTag()
        ));
    }

    /**
     * Returns all greeting messages for the resolved locale – useful for
     * testing all translations at once.
     */
    @GetMapping("/all")
    public ResponseEntity<ApiResponse<Map<String, String>>> all(Locale locale) {
        Map<String, String> messages = Map.of(
                "hello",     messageService.getMessage("greeting.hello",     locale),
                "welcome",   messageService.getMessage("greeting.welcome",   locale, "Alice"),
                "goodbye",   messageService.getMessage("greeting.goodbye",   locale, "Alice"),
                "morning",   messageService.getMessage("greeting.morning",   locale, "Alice"),
                "afternoon", messageService.getMessage("greeting.afternoon", locale, "Alice"),
                "evening",   messageService.getMessage("greeting.evening",   locale, "Alice")
        );
        return ResponseEntity.ok(ApiResponse.ok(messages, locale.toLanguageTag()));
    }
}
