package com.cts.springboot.exception;

public class ReassessmentNotEligibleException extends RuntimeException {
    public ReassessmentNotEligibleException(String message) {
        super(message);
    }
}
