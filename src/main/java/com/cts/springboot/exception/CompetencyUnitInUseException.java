package com.cts.springboot.exception;

public class CompetencyUnitInUseException extends RuntimeException {
    public CompetencyUnitInUseException(String message) {
        super(message);
    }
}
