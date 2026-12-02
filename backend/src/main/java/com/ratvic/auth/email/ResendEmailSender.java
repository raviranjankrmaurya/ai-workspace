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
                            .map(errorBody -> new EmailDeliveryException(
                                    "Resend rejected the message (" + response.statusCode().value() + "): "
                                            + summarise(errorBody))))
                    .bodyToMono(String.class)
                    .timeout(Duration.ofSeconds(15))
                    .block();
            log.info("Verification email sent to {}", mask(to));
        } catch (EmailDeliveryException ex) {
            log.warn("Resend refused the email to {}: {}", mask(to), ex.getMessage());
            throw ex;
        } catch (RuntimeException ex) {
            log.warn("Could not reach Resend for {}: {}", mask(to), ex.getMessage());
            throw new EmailDeliveryException("Could not reach Resend: " + ex.getMessage(), ex);
        }
    }

    /** Resend answers with JSON like {"message":"...","name":"validation_error"}; keep the message. */
    private static String summarise(String body) {
        if (body == null || body.isBlank()) {
            return "no detail returned";
        }
        String trimmed = body.trim();
        int key = trimmed.indexOf("\"message\"");
        if (key >= 0) {
            int start = trimmed.indexOf('"', trimmed.indexOf(':', key) + 1);
            int end = start >= 0 ? trimmed.indexOf('"', start + 1) : -1;
            if (start >= 0 && end > start) {
                return trimmed.substring(start + 1, end);
            }
        }
        return trimmed.length() > 200 ? trimmed.substring(0, 200) : trimmed;
    }

    private static String mask(String email) {
        int at = email.indexOf('@');
        if (at <= 1) {
            return "***";
        }
        return email.charAt(0) + "***" + email.substring(at);
    }
}
