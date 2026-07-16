package com.cts.springboot.exception;

public class DuplicateTradeCodeException extends RuntimeException {
    public DuplicateTradeCodeException(String message) {
        super(message);
    }
}
