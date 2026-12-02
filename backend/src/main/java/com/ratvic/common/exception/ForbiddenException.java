package com.ratvic.common.exception;

import org.springframework.http.HttpStatus;

/** The caller may not access this resource. */
public class ForbiddenException extends ApiException {

    public ForbiddenException(String message) {
        super(HttpStatus.FORBIDDEN, "FORBIDDEN", message);
    }
}
