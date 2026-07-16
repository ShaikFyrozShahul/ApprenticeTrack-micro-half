package com.cts.springboot.exception;

public class InvalidReassessmentDateException extends RuntimeException {
    public InvalidReassessmentDateException(String message) {
        super(message);
    }
}
