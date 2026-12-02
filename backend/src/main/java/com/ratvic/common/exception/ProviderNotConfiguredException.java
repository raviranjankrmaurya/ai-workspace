package com.ratvic.common.exception;

import org.springframework.http.HttpStatus;

/** The provider has no credentials configured. */
public class ProviderNotConfiguredException extends ApiException {

    public ProviderNotConfiguredException(String message) {
        super(HttpStatus.SERVICE_UNAVAILABLE, "PROVIDER_NOT_CONFIGURED", message);
    }
}
