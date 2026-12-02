package com.ratvic.common.exception;

import org.springframework.http.HttpStatus;

/** The request conflicts with current state. */
public class ConflictException extends ApiException {

    public ConflictException(String message) {
        super(HttpStatus.CONFLICT, "CONFLICT", message);
    }
}
