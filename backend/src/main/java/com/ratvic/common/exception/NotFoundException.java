package com.ratvic.common.exception;

import org.springframework.http.HttpStatus;

/** The requested resource does not exist. */
public class NotFoundException extends ApiException {

    public NotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, "NOT_FOUND", message);
    }
}
