package com.cts.springboot.exception;

public class InvalidCourseDurationException extends RuntimeException {
    public InvalidCourseDurationException(String message) {
        super(message);
    }
}
