package com.i18n.service;

import org.springframework.context.MessageSource;
import org.springframework.stereotype.Service;

import java.util.Locale;

/**
 * Convenience wrapper around {@link MessageSource}.
 *
 * <p>All controllers and exception handlers should resolve messages through
 * this service rather than calling {@link MessageSource} directly, so that the
 * single place for message resolution can be easily extended (e.g. to add
 * caching or metrics).
 */
@Service
public class MessageService {

    private final MessageSource messageSource;

    public MessageService(MessageSource messageSource) {
        this.messageSource = messageSource;
    }

    /**
     * Resolves a message key with optional arguments.
     *
     * @param key    the message key (e.g. {@code greeting.welcome})
     * @param locale the target locale
     * @param args   optional {@link java.text.MessageFormat} arguments
     * @return the resolved and formatted message, or the key itself if not found
     */
    public String getMessage(String key, Locale locale, Object... args) {
        return messageSource.getMessage(key, args, key, locale);
    }

    /**
     * Resolves a message key with no arguments.
     */
    public String getMessage(String key, Locale locale) {
        return getMessage(key, locale, (Object[]) null);
    }
}
