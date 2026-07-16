package com.cts.auth.exception;

public class ResetTokenAlreadyUsedException extends RuntimeException {
    public ResetTokenAlreadyUsedException(String message) {
        super(message);
    }
}
