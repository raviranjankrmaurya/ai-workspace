package com.ratvic.integration;

import com.ratvic.support.IntegrationTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Operators must be able to retarget a model id when a provider retires it. */
class ModelAdminIntegrationTest extends IntegrationTestSupport {

    @BeforeEach
    void setUp() {
        resetDatabase();
        seedOpenAiModel();
    }

    private String adminToken(String email) throws Exception {
        String token = registerAndGetToken(email);
        jdbcTemplate.update("update users set role = 'ADMIN' where email = ?", email);
        // Re-login so the new role lands in the token.
        var result = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/api/v1/auth/login")
                        .contentType(APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"Password12345\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();
    }

    @Test
    void retargetsAModelIdWithoutRedeploying() throws Exception {
        String token = adminToken("admin@example.com");

        mockMvc.perform(patch("/api/v1/admin/models/gpt-4o-mini")
                        .header("Authorization", bearer(token))
                        .contentType(APPLICATION_JSON)
                        .content("{\"upstreamModelKey\":\"gpt-4.1-mini\",\"displayName\":\"GPT 4.1 mini\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.upstreamModelKey").value("gpt-4.1-mini"))
                .andExpect(jsonPath("$.data.displayName").value("GPT 4.1 mini"));

        mockMvc.perform(get("/api/v1/admin/models").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].modelKey").value("gpt-4o-mini"))
                .andExpect(jsonPath("$.data[0].upstreamModelKey").value("gpt-4.1-mini"));
    }

    @Test
    void aNormalUserCannotChangeModels() throws Exception {
        String token = registerAndGetToken("plain@example.com");

        mockMvc.perform(patch("/api/v1/admin/models/gpt-4o-mini")
                        .header("Authorization", bearer(token))
                        .contentType(APPLICATION_JSON)
                        .content("{\"enabled\":false}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void rejectsAnUnknownModel() throws Exception {
        String token = adminToken("admin2@example.com");

        mockMvc.perform(patch("/api/v1/admin/models/" + UUID.randomUUID())
                        .header("Authorization", bearer(token))
                        .contentType(APPLICATION_JSON)
                        .content("{\"enabled\":false}"))
                .andExpect(status().isNotFound());
    }
}
