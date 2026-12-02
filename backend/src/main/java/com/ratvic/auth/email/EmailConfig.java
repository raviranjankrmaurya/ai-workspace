package com.ratvic.auth.email;

import com.ratvic.config.EmailProperties;
import com.ratvic.config.SmtpProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Transport order: SMTP when configured (works without a verified sending domain), then Resend,
 * then a logging fallback that reports itself as not configured.
 */
@Configuration
public class EmailConfig {

    private static final Logger log = LoggerFactory.getLogger(EmailConfig.class);

    @Bean
    public EmailSender emailSender(EmailProperties properties, SmtpProperties smtp) {
        if (smtp.configured()) {
            log.info("Email transport: SMTP {}:{}", smtp.host(), smtp.portOrDefault());
            return new SmtpEmailSender(smtp, properties);
        }
        if (properties.configured()) {
            log.info("Email transport: Resend API");
            return new ResendEmailSender(properties);
        }
        log.warn("Email transport: none configured (RESEND_API_KEY or SMTP_HOST). Verification codes are logged.");
        return new LoggingEmailSender();
    }
}
