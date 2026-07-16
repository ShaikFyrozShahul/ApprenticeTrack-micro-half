package com.cts.springboot.exception;

public class ActivePlacementsExistException extends RuntimeException {
    public ActivePlacementsExistException(String message) {
        super(message);
    }
}
