package com.cts.springboot.exception;

public class DuplicateCompetencyResultException extends RuntimeException {
    public DuplicateCompetencyResultException(String message) {
        super(message);
    }
}
