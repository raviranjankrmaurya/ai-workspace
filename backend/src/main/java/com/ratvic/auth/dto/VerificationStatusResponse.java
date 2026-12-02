package com.ratvic.auth.dto;

/** Result of sending (or resending) a verification email. */
public record VerificationStatusResponse(boolean sent, boolean transportConfigured, String transport,
                                         String message, String detail) {

    public VerificationStatusResponse(boolean sent, boolean transportConfigured, String transport,
                                      String message) {
        this(sent, transportConfigured, transport, message, null);
    }
}
