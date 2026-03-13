package com.smsmaster.dto;

/**
 * Response returned after an OTP verification attempt.
 */
public record OtpVerifyResponse(boolean valid, String message) {}
