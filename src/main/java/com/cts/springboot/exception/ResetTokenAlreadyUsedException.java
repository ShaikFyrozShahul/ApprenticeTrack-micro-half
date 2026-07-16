package com.cts.springboot.exception;

public class ResetTokenAlreadyUsedException extends RuntimeException {
    public ResetTokenAlreadyUsedException(String message) {
        super(message);
    }
}
