package com.cts.springboot.exception;

public class PlacementNotFoundException extends RuntimeException {
    public PlacementNotFoundException(String message) {
        super(message);
    }
}
