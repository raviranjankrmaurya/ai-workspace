package com.ratvic.auth.email;

/** Delivery seam for transactional mail. */
public interface EmailSender {

    boolean isConfigured();

    /** Human-readable name of the transport, shown in diagnostics. */
    String describe();

    void send(String to, String subject, String htmlBody, String textBody);
}
