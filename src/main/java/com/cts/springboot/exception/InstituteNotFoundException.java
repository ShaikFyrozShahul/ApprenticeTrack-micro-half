package com.cts.springboot.exception;

public class InstituteNotFoundException extends RuntimeException {

    public InstituteNotFoundException(String message) {
        super(message);
    }
}
