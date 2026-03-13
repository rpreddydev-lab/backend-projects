package com.designpatterns.chain;

public class SqlInjectionCheckHandler extends ValidationHandler {
    private static final String[] BANNED = {"drop", "delete", "truncate", "--", ";"};
    @Override protected String validate(String request) {
        String lower = request.toLowerCase();
        for (String banned : BANNED) {
            if (lower.contains(banned)) return "FAIL: potential SQL injection detected: " + banned;
        }
        return null;
    }
}
