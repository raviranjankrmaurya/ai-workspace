package com.ratvic.integration;

import com.ratvic.support.CapturingEmailSender;
import com.ratvic.support.IntegrationTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class EmailVerificationIntegrationTest extends IntegrationTestSupport {

    @TestConfiguration
    static class CapturingEmailConfig {
        /** Different bean name from EmailConfig's, and @Primary wins the EmailSender injection point. */
        @Bean
        @Primary
        CapturingEmailSender capturingEmailSender() {
            return new CapturingEmailSender();
        }
    }

    private final CapturingEmailSender mail;

    @Autowired
    EmailVerificationIntegrationTest(CapturingEmailSender mail) {
        this.mail = mail;
    }

    @BeforeEach
    void setUp() {
        resetDatabase();
        mail.clear();
    }

    @Test
    void registerSendsAVerificationLinkThatVerifiesTheAccount() throws Exception {
        String token = registerAndGetToken("verify@example.com");

        assertThat(mail.messages()).hasSize(1);
        assertThat(mail.messages().get(0).to()).isEqualTo("verify@example.com");
        String verificationToken = mail.lastToken();
        assertThat(verificationToken).isNotBlank();

        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.emailVerified").value(false));

        mockMvc.perform(post("/api/v1/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + verificationToken + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.emailVerified").value(true));

        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.emailVerified").value(true));
    }

    @Test
    void rejectsAnUnknownOrExpiredToken() throws Exception {
        registerAndGetToken("badtoken@example.com");

        mockMvc.perform(post("/api/v1/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"not-a-real-token\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("BAD_REQUEST"));
    }

    @Test
    void resendIsRateLimitedAndReportsTransport() throws Exception {
        String token = registerAndGetToken("resend@example.com");

        mockMvc.perform(post("/api/v1/auth/resend-verification").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sent").value(true))
                .andExpect(jsonPath("$.data.transportConfigured").value(true));

        mockMvc.perform(post("/api/v1/auth/resend-verification").header("Authorization", bearer(token)))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.error.code").value("RATE_LIMITED"));

        assertThat(mail.messages()).hasSize(2);
    }

    @Test
    void verifiedAccountCannotResend() throws Exception {
        String token = registerAndGetToken("already@example.com");
        String verificationToken = mail.lastToken();

        mockMvc.perform(post("/api/v1/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + verificationToken + "\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/auth/resend-verification").header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest());
    }
}
