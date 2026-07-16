package com.cts.springboot.exception;

public class DuplicateStipendDisbursementException extends RuntimeException {
    public DuplicateStipendDisbursementException(String message) {
        super(message);
    }
}
