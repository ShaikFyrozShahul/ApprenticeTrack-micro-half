package com.cts.springboot.exception;

public class DuplicateTradeTestException extends RuntimeException {
    public DuplicateTradeTestException(String message) {
        super(message);
    }
}
