package com.cts.springboot.exception;

public class EmployerNotActiveException extends RuntimeException {
    public EmployerNotActiveException(String message) {
        super(message);
    }
}
