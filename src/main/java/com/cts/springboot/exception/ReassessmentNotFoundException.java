package com.cts.springboot.exception;

public class ReassessmentNotFoundException extends RuntimeException {
    public ReassessmentNotFoundException(String message) {
        super(message);
    }
}
