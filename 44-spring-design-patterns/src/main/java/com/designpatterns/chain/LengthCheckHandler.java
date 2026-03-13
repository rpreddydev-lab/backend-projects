package com.designpatterns.chain;

public class LengthCheckHandler extends ValidationHandler {
    @Override protected String validate(String request) {
        return (request.length() > 255) ? "FAIL: request exceeds 255 chars" : null;
    }
}
