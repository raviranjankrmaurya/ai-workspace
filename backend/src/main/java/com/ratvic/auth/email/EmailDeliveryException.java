package com.ratvic.auth.email;

/** The transport refused the message; {@link #getMessage()} carries the provider's own explanation. */
public class EmailDeliveryException extends RuntimeException {

    public EmailDeliveryException(String message) {
        super(message);
    }

    public EmailDeliveryException(String message, Throwable cause) {
        super(message, cause);
    }
}
