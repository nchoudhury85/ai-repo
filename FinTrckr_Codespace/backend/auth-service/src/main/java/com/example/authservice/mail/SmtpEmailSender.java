package com.example.authservice.mail;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.mail.enabled", havingValue = "true")
public class SmtpEmailSender implements EmailSender {

    private final JavaMailSender mailSender;
    private final String from;

    public SmtpEmailSender(JavaMailSender mailSender, @Value("${app.mail.from}") String from) {
        this.mailSender = mailSender;
        this.from = from;
    }

    @Override
    public void sendVerificationEmail(String toAddress, String name, String verificationLink) {
        SimpleMailMessage msg = new SimpleMailMessage();
        msg.setFrom(from);
        msg.setTo(toAddress);
        msg.setSubject("Verify your FinTrckr email address");
        msg.setText("Hi " + (name == null ? "there" : name) + ",\n\n"
                + "Confirm your email address to finish creating your account:\n\n"
                + verificationLink + "\n\n"
                + "This link expires in 24 hours. If you didn't sign up, you can ignore this email.\n");
        mailSender.send(msg);
    }
}
