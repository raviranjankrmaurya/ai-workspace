package com.ratvic.auth.email;

import com.ratvic.config.EmailProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class EmailConfig {

    @Bean
    public EmailSender emailSender(EmailProperties properties) {
        return properties.configured() ? new ResendEmailSender(properties) : new LoggingEmailSender();
    }
}
