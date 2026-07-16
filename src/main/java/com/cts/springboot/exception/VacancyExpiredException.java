package com.cts.springboot.exception;

public class VacancyExpiredException extends RuntimeException {
    public VacancyExpiredException(String message) {
        super(message);
    }
}
