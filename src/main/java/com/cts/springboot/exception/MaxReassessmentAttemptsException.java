package com.cts.springboot.exception;

public class MaxReassessmentAttemptsException extends RuntimeException {
    public MaxReassessmentAttemptsException(String message) {
        super(message);
    }
}
