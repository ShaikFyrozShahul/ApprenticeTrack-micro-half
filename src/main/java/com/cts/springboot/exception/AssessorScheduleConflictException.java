package com.cts.springboot.exception;

public class AssessorScheduleConflictException extends RuntimeException {
    public AssessorScheduleConflictException(String message) {
        super(message);
    }
}
