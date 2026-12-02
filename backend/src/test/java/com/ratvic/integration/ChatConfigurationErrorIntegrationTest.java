package com.ratvic.integration;

import com.ratvic.support.IntegrationTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Without provider credentials the API must fail loudly instead of faking an answer. */
class ChatConfigurationErrorIntegrationTest extends IntegrationTestSupport {

    @BeforeEach
    void setUp() {
        resetDatabase();
        seedOpenAiModel();
    }

    @Test
    void reportsMissingProviderConfiguration() throws Exception {
        String token = registerAndGetToken("nokey@example.com");
        String response = mockMvc.perform(post("/api/v1/chat/conversations")
                        .header("Authorization", bearer(token))
                        .contentType(APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String conversationId = objectMapper.readTree(response).path("data").path("id").asText();

        mockMvc.perform(post("/api/v1/chat/conversations/" + conversationId + "/stream")
                        .header("Authorization", bearer(token))
                        .contentType(APPLICATION_JSON)
                        .content("{\"content\":\"hello\",\"modelKey\":\"gpt-4o-mini\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error.code").value("PROVIDER_NOT_CONFIGURED"));

        mockMvc.perform(post("/api/v1/search")
                        .header("Authorization", bearer(token))
                        .contentType(APPLICATION_JSON)
                        .content("{\"query\":\"latest spring boot\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error.code").value("PROVIDER_NOT_CONFIGURED"));
    }

    @Test
    void listsModelsWithAvailabilityFlags() throws Exception {
        String token = registerAndGetToken("models@example.com");

        mockMvc.perform(get("/api/v1/models").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].modelKey").value("gpt-4o-mini"))
                .andExpect(jsonPath("$.data[0].available").value(false));

        mockMvc.perform(get("/api/v1/models/available").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isEmpty());

        mockMvc.perform(get("/api/v1/models/providers").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].key").value("openai"))
                .andExpect(jsonPath("$.data[0].configured").value(false));
    }
}
