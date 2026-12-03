package com.ratvic.auth.email;

import com.ratvic.config.EmailProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Sends mail through the Resend HTTP API (https://resend.com/docs/api-reference/emails/send-email). */
public class ResendEmailSender implements EmailSender {

    private static final Logger log = LoggerFactory.getLogger(ResendEmailSender.class);

    private final EmailProperties properties;
    private final WebClient webClient;

    public ResendEmailSender(EmailProperties properties) {
        this.properties = properties;
        this.webClient = WebClient.builder()
                .baseUrl(properties.resendBaseUrl() == null || properties.resendBaseUrl().isBlank()
                        ? "https://api.resend.com" : properties.resendBaseUrl())
                .build();
    }

    @Override
    public boolean isConfigured() {
        return properties.configured();
    }

    @Override
    public String describe() {
        return "resend";
    }

    @Override
    public void send(String to, String subject, String htmlBody, String textBody) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("from", properties.fromOrDefault());
        body.put("to", List.of(to));
        body.put("subject", subject);
        body.put("html", htmlBody);
        body.put("text", textBody);

        try {
            webClient.post()
                    .uri("/emails")
                    .header("Authorization", "Bearer " + properties.resendApiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(body)
                    .retrieve()
                    .onStatus(status -> status.isError(), response -> response.bodyToMono(String.class)
                            .defaultIfEmpty("")
                            .map(errorBody -> new IllegalStateException(
                                    "Resend rejected the email (" + response.statusCode().value() + ")")))
                    .bodyToMono(String.class)
                    .timeout(Duration.ofSeconds(15))
                    .block();
            log.info("Verification email sent to {}", mask(to));
        } catch (RuntimeException ex) {
            log.warn("Could not send email via Resend to {}: {}", mask(to), ex.getMessage());
            throw ex;
        }
    }

    private static String mask(String email) {
        int at = email.indexOf('@');
        if (at <= 1) {
            return "***";
        }
        return email.charAt(0) + "***" + email.substring(at);
    }
}
