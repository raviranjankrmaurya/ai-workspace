package com.ratvic.common.exception;

import org.springframework.http.HttpStatus;

/** Too many requests. */
public class RateLimitExceededException extends ApiException {

    public RateLimitExceededException(String message) {
        super(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED", message);
    }
}
