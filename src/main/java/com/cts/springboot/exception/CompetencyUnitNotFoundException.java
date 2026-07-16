package com.cts.springboot.exception;

public class CompetencyUnitNotFoundException extends RuntimeException {
    public CompetencyUnitNotFoundException(String message) {
        super(message);
    }
}
