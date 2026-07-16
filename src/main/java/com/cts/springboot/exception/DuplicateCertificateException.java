package com.cts.springboot.exception;

public class DuplicateCertificateException extends RuntimeException {
    public DuplicateCertificateException(String message) {
        super(message);
    }
}
