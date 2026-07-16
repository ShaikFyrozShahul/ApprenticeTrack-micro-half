package com.cts.springboot.exception;

public class RoleAssignmentNotFoundException extends RuntimeException {
    public RoleAssignmentNotFoundException(String message) {
        super(message);
    }
}
