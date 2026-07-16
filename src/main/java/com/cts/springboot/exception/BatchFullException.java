package com.cts.springboot.exception;

public class BatchFullException extends RuntimeException {
    public BatchFullException(String message) {
        super(message);
    }
}
