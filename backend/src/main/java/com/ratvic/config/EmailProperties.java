package com.ratvic.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.email")
public record EmailProperties(String from, String resendApiKey, String resendBaseUrl, String appUrl) {

    public boolean configured() {
        return resendApiKey != null && !resendApiKey.isBlank();
    }

    public String fromOrDefault() {
        return from == null || from.isBlank() ? "Ratvic <onboarding@resend.dev>" : from;
    }

    public String appUrlOrDefault() {
        return appUrl == null || appUrl.isBlank() ? "http://localhost:3000" : appUrl.replaceAll("/$", "");
    }
}
