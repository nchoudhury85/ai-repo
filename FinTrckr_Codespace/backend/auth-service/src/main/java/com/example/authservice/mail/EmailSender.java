package com.example.authservice.mail;

public interface EmailSender {
    void sendVerificationEmail(String toAddress, String name, String verificationLink);
}
