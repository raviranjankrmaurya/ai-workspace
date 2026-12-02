package com.ratvic.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class IntegrationTestSupport {

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    @Autowired
    protected ObjectMapper objectMapper;

    protected void resetDatabase() {
        for (String table : new String[]{"user_provider_keys", "citations", "tool_executions", "search_results", "search_sessions",
                "messages", "conversations", "refresh_tokens", "model_configurations", "model_providers", "users"}) {
            jdbcTemplate.execute("delete from " + table);
        }
    }

    protected void seedOpenAiModel() {
        UUID providerId = UUID.fromString("11111111-1111-4111-8111-111111111111");
        jdbcTemplate.update("insert into model_providers (id, provider_key, display_name, enabled) values (?,?,?,?)",
                providerId, "openai", "OpenAI", true);
        jdbcTemplate.update("""
                insert into model_configurations (id, provider_id, model_key, display_name, context_window,
                    max_output_tokens, input_cost_per_million, output_cost_per_million, capabilities, tier,
                    supports_streaming, supports_tools, is_default, enabled)
                values (?,?,?,?,?,?,?,?,?,?,?,?,?,?)
                """,
                UUID.fromString("a0000001-0000-4000-8000-000000000001"), providerId, "gpt-4o-mini",
                "GPT-4o mini", 128000, 4096, 0.15, 0.6, "chat,code", "FAST", true, true, true, true);
    }

    protected String registerAndGetToken(String email) throws Exception {
        String body = objectMapper.writeValueAsString(new RegisterPayload(email, "Password12345", "Tester"));
        String response = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        JsonNode node = objectMapper.readTree(response);
        return node.path("data").path("accessToken").asText();
    }

    protected String bearer(String token) {
        return "Bearer " + token;
    }

    public record RegisterPayload(String email, String password, String displayName) {
    }
}
