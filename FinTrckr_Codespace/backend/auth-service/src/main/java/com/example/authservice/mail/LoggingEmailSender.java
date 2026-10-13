package com.example.authservice.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * DEV ONLY (default). Logs the verification link instead of emailing it, so the flow works
 * with no SMTP server. The link is a credential: never run with this sender in production,
 * since log access would then equal the ability to verify any address.
 */
@Component
@ConditionalOnProperty(name = "app.mail.enabled", havingValue = "false", matchIfMissing = true)
public class LoggingEmailSender implements EmailSender {

    private static final Logger log = LoggerFactory.getLogger(LoggingEmailSender.class);

    @Override
    public void sendVerificationEmail(String toAddress, String name, String verificationLink) {
        log.warn("[DEV MAIL] Verification link for {}: {}", toAddress, verificationLink);
    }
}
