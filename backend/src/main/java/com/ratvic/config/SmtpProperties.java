package com.ratvic.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Optional SMTP transport. Useful when no sending domain is verified yet: a Gmail app password is
 * enough to deliver verification codes to any address.
 */
@ConfigurationProperties("app.email.smtp")
public record SmtpProperties(String host, Integer port, String username, String password, Boolean startTls) {

    public boolean configured() {
        return host != null && !host.isBlank();
    }

    public int portOrDefault() {
        return port == null ? 587 : port;
    }

    public boolean startTlsOrDefault() {
        return startTls == null || startTls;
    }
}
