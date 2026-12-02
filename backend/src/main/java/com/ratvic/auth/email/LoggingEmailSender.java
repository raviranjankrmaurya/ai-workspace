package com.ratvic.auth.email;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Development fallback: no transport configured, so the message is logged (never the credentials).
 * The API reports {@code emailConfigured: false} so the UI can say so honestly.
 */
public class LoggingEmailSender implements EmailSender {

    private static final Logger log = LoggerFactory.getLogger(LoggingEmailSender.class);

    @Override
    public boolean isConfigured() {
        return false;
    }

    @Override
    public String describe() {
        return "log-only";
    }

    @Override
    public void send(String to, String subject, String htmlBody, String textBody) {
        log.warn("Email transport is not configured; message for {} was not delivered. Subject: {}", to, subject);
        log.info("Email body (dev only): {}", textBody);
    }
}
