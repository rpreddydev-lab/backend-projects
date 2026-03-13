package com.emailmaster.service;

import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.util.Locale;
import java.util.Map;

/**
 * Renders Thymeleaf email templates to HTML strings.
 *
 * <p>Templates live in {@code src/main/resources/templates/email/}.
 * Example: {@code templateName = "welcome"} → {@code templates/email/welcome.html}.
 */
@Service
public class EmailTemplateService {

    private final TemplateEngine templateEngine;

    public EmailTemplateService(TemplateEngine templateEngine) {
        this.templateEngine = templateEngine;
    }

    /**
     * Render a Thymeleaf template and return the resulting HTML.
     *
     * @param templateName template name (without path or extension)
     * @param variables    context variables
     */
    public String render(String templateName, Map<String, Object> variables) {
        Context ctx = new Context(Locale.ENGLISH);
        if (variables != null) {
            ctx.setVariables(variables);
        }
        return templateEngine.process("email/" + templateName, ctx);
    }
}
