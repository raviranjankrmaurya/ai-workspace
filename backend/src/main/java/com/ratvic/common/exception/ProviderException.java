package com.ratvic.common.exception;

import org.springframework.http.HttpStatus;

/** The upstream provider call failed. */
public class ProviderException extends ApiException {

    public ProviderException(String message) {
        super(HttpStatus.BAD_GATEWAY, "PROVIDER_ERROR", message);
    }
}
