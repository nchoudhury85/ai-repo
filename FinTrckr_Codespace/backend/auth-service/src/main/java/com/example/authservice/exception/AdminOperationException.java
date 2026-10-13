package com.example.authservice.exception;

public class AdminOperationException extends RuntimeException {
    private final boolean notFound;
    public AdminOperationException(String message, boolean notFound) {
        super(message);
        this.notFound = notFound;
    }
    public boolean isNotFound() { return notFound; }
}
