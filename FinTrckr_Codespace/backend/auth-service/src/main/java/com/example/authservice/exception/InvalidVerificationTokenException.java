package com.example.authservice.exception;

public class InvalidVerificationTokenException extends RuntimeException {
    public InvalidVerificationTokenException() {
        // Same message for unknown, used and expired: don't tell a guesser which it was.
        super("This verification link is invalid or has expired.");
    }
}
