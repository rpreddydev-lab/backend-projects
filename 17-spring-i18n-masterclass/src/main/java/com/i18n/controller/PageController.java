package com.i18n.controller;

import com.i18n.config.I18nProperties;
import com.i18n.service.FormattingService;
import com.i18n.service.MessageService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.Locale;

/**
 * Thymeleaf page controller – serves the HTML views.
 *
 * <p>All views use {@code #{...}} Thymeleaf message expressions which resolve
 * keys via the configured {@link org.springframework.context.MessageSource}.
 * The locale is determined by the active {@code LocaleResolver}.
 */
@Controller
public class PageController {

    private final MessageService   messageService;
    private final FormattingService formattingService;
    private final I18nProperties    i18nProperties;

    public PageController(MessageService messageService,
                          FormattingService formattingService,
                          I18nProperties i18nProperties) {
        this.messageService    = messageService;
        this.formattingService = formattingService;
        this.i18nProperties    = i18nProperties;
    }

    /** Home page. */
    @GetMapping("/")
    public String home(Model model, Locale locale) {
        model.addAttribute("locale",           locale);
        model.addAttribute("supportedLocales", i18nProperties.supportedLocaleList());
        model.addAttribute("rtl",              isRtl(locale));
        return "index";
    }

    /** Greeting demo page. */
    @GetMapping("/greeting")
    public String greeting(Model model, Locale locale) {
        model.addAttribute("locale",    locale);
        model.addAttribute("hello",     messageService.getMessage("greeting.hello",   locale));
        model.addAttribute("welcome",   messageService.getMessage("greeting.welcome", locale, "Alice"));
        model.addAttribute("morning",   messageService.getMessage("greeting.morning",   locale, "Alice"));
        model.addAttribute("afternoon", messageService.getMessage("greeting.afternoon", locale, "Alice"));
        model.addAttribute("evening",   messageService.getMessage("greeting.evening",   locale, "Alice"));
        model.addAttribute("rtl",       isRtl(locale));
        return "greeting";
    }

    /** Formatting demo page. */
    @GetMapping("/formatting")
    public String formatting(Model model, Locale locale) {
        model.addAttribute("locale",      locale);
        model.addAttribute("formatting",  formattingService.format(locale));
        model.addAttribute("rtl",         isRtl(locale));
        return "formatting";
    }

    private boolean isRtl(Locale locale) {
        return "ar".equals(locale.getLanguage()) ||
               "he".equals(locale.getLanguage()) ||
               "fa".equals(locale.getLanguage());
    }
}
