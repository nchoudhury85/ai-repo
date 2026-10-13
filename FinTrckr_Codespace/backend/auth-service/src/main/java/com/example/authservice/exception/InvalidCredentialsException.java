package com.example.authservice.exception;

public class InvalidCredentialsException extends RuntimeException {
    public InvalidCredentialsException() {
        // Deliberately vague — never reveal whether the email or the password was wrong.
        super("Invalid email or password");
    }
}
