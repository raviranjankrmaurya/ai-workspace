package com.ratvic.integration;

import com.ratvic.support.IntegrationTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Bring-your-own-key: storage, masking, model availability and removal. */
class UserProviderKeyIntegrationTest extends IntegrationTestSupport {

    @BeforeEach
    void setUp() {
        resetDatabase();
        seedOpenAiModel();
    }

    @Test
    void storesTheKeyEncryptedAndExposesOnlyAHint() throws Exception {
        String token = registerAndGetToken("byok@example.com");
        String apiKey = "sk-proj-supersecret-9876";

        mockMvc.perform(put("/api/v1/users/me/keys/openai")
                        .header("Authorization", bearer(token))
                        .contentType(APPLICATION_JSON)
                        .content("{\"apiKey\":\"" + apiKey + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.provider").value("openai"))
                .andExpect(jsonPath("$.data.configured").value(true))
                .andExpect(jsonPath("$.data.hint").value("••••9876"))
                .andExpect(jsonPath("$.data.serverConfigured").value(false));

        String stored = jdbcTemplate.queryForObject(
                "select encrypted_key from user_provider_keys", String.class);
        assertThat(stored).isNotNull().doesNotContain(apiKey).doesNotContain("supersecret");

        mockMvc.perform(get("/api/v1/users/me/keys").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].hint").value("••••9876"));
    }

    @Test
    void aUserKeyMakesTheModelAvailable() throws Exception {
        String token = registerAndGetToken("avail@example.com");

        mockMvc.perform(get("/api/v1/models").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].available").value(false));

        mockMvc.perform(put("/api/v1/users/me/keys/openai")
                        .header("Authorization", bearer(token))
                        .contentType(APPLICATION_JSON)
                        .content("{\"apiKey\":\"sk-user-owned-key-1234\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/models").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].available").value(true));

        mockMvc.perform(get("/api/v1/models/available").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));
    }

    @Test
    void removesTheKeyAndValidatesInput() throws Exception {
        String token = registerAndGetToken("remove@example.com");

        mockMvc.perform(put("/api/v1/users/me/keys/openai")
                        .header("Authorization", bearer(token))
                        .contentType(APPLICATION_JSON)
                        .content("{\"apiKey\":\"sk-remove-me-5678\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/v1/users/me/keys/openai").header("Authorization", bearer(token)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/users/me/keys").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));

        mockMvc.perform(put("/api/v1/users/me/keys/not-a-provider")
                        .header("Authorization", bearer(token))
                        .contentType(APPLICATION_JSON)
                        .content("{\"apiKey\":\"sk-something-long-enough\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/v1/users/me/keys/openai")
                        .header("Authorization", bearer(token))
                        .contentType(APPLICATION_JSON)
                        .content("{\"apiKey\":\"short\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void acceptsAnyOpenAiCompatibleProvider() throws Exception {
        String token = registerAndGetToken("custom@example.com");

        mockMvc.perform(put("/api/v1/users/me/keys/openrouter")
                        .header("Authorization", bearer(token))
                        .contentType(APPLICATION_JSON)
                        .content("{\"apiKey\":\"sk-or-v1-abcdef123456\","
                                + "\"baseUrl\":\"https://openrouter.ai/api/v1\","
                                + "\"model\":\"meta-llama/llama-3.1-70b-instruct\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.custom").value(true))
                .andExpect(jsonPath("$.data.baseUrl").value("https://openrouter.ai/api/v1"))
                .andExpect(jsonPath("$.data.model").value("meta-llama/llama-3.1-70b-instruct"));

        // The endpoint shows up as a model only for its owner.
        mockMvc.perform(get("/api/v1/models").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.modelKey == 'custom:openrouter')].available").value(true));

        String stranger = registerAndGetToken("customstranger@example.com");
        mockMvc.perform(get("/api/v1/models").header("Authorization", bearer(stranger)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.modelKey == 'custom:openrouter')]").isEmpty());
    }

    @Test
    void aCustomProviderNeedsABaseUrlAndModel() throws Exception {
        String token = registerAndGetToken("custombad@example.com");

        mockMvc.perform(put("/api/v1/users/me/keys/myendpoint")
                        .header("Authorization", bearer(token))
                        .contentType(APPLICATION_JSON)
                        .content("{\"apiKey\":\"sk-something-long-enough\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/v1/users/me/keys/myendpoint")
                        .header("Authorization", bearer(token))
                        .contentType(APPLICATION_JSON)
                        .content("{\"apiKey\":\"sk-something-long-enough\",\"baseUrl\":\"ftp://x\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void keysArePrivateToTheOwner() throws Exception {
        String owner = registerAndGetToken("keyowner@example.com");
        String stranger = registerAndGetToken("keystranger@example.com");

        mockMvc.perform(put("/api/v1/users/me/keys/openai")
                        .header("Authorization", bearer(owner))
                        .contentType(APPLICATION_JSON)
                        .content("{\"apiKey\":\"sk-owner-only-1111\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/users/me/keys").header("Authorization", bearer(stranger)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));
    }
}
