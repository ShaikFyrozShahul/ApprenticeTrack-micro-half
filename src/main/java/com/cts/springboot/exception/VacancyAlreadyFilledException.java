package com.cts.springboot.exception;

public class VacancyAlreadyFilledException extends RuntimeException {
    public VacancyAlreadyFilledException(String message) {
        super(message);
    }
}
