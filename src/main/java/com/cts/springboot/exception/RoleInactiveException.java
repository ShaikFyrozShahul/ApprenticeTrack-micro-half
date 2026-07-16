package com.cts.springboot.exception;

public class RoleInactiveException extends RuntimeException {
    public RoleInactiveException(String message) {
        super(message);
    }
}
