package com.cts.springboot.exception;

public class DuplicateUnitCodeException extends RuntimeException {
    public DuplicateUnitCodeException(String message) {
        super(message);
    }
}
