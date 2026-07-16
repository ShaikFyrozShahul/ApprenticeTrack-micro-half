package com.cts.springboot.exception;

public class DuplicatePlacementException extends RuntimeException {
    public DuplicatePlacementException(String message) {
        super(message);
    }
}
