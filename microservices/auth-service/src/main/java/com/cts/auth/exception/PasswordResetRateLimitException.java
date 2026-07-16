package com.cts.auth.exception;

public class PasswordResetRateLimitException extends RuntimeException {
    public PasswordResetRateLimitException(String message) {
        super(message);
    }
}
