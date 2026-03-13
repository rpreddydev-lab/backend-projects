package com.smsmaster.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class SmsNotFoundException extends RuntimeException {
    public SmsNotFoundException(String id) {
        super("SMS record not found: " + id);
    }
}
