package com.designpatterns.chain;

public class NullCheckHandler extends ValidationHandler {
    @Override protected String validate(String request) {
        return (request == null || request.isBlank()) ? "FAIL: request is null or blank" : null;
    }
}
