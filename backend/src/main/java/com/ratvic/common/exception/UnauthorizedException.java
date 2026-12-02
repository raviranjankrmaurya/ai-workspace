package com.ratvic.common.exception;

import org.springframework.http.HttpStatus;

/** Missing or invalid credentials. */
public class UnauthorizedException extends ApiException {

    public UnauthorizedException(String message) {
        super(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", message);
    }
}
