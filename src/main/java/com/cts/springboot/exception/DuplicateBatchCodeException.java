package com.cts.springboot.exception;

public class DuplicateBatchCodeException extends RuntimeException {
    public DuplicateBatchCodeException(String message) {
        super(message);
    }
}
