package com.designpatterns.chain;

import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

/**
 * Chain of Responsibility pattern — request validation pipeline.
 */
@Slf4j
public abstract class ValidationHandler {

    @Setter
    private ValidationHandler next;

    public final String handle(String request) {
        String result = validate(request);
        if (result != null) return result;
        if (next != null) return next.handle(request);
        return "OK";
    }

    protected abstract String validate(String request);
}
