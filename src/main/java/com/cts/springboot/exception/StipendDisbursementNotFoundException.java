package com.cts.springboot.exception;

public class StipendDisbursementNotFoundException extends RuntimeException {
    public StipendDisbursementNotFoundException(String message) {
        super(message);
    }
}
