package com.ratvic.integration;

import com.ratvic.support.FakeHttpServer;
import com.ratvic.support.IntegrationTestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SearchIntegrationTest extends IntegrationTestSupport {

    private static final String SERPER_BODY = """
            {
              "organic": [
                {"title": "Spring Boot 3.4 released", "link": "https://spring.io/blog/spring-boot-3-4",
                 "snippet": "Spring Boot 3.4 is now available with virtual thread support."},
                {"title": "Observability improvements", "link": "https://docs.spring.io/spring-boot/observability",
                 "snippet": "Micrometer and OpenTelemetry integrations are simplified."}
              ],
              "relatedSearches": [{"query": "spring boot 3.4 migration guide"}]
            }
            """;

    private static final String ANSWER_BODY = """
            data: {"choices":[{"delta":{"content":"Spring Boot 3.4 adds virtual thread support [1] "},"finish_reason":null}]}

            data: {"choices":[{"delta":{"content":"and simpler observability [2]."},"finish_reason":null}]}

            data: {"choices":[{"delta":{},"finish_reason":"stop"}],"usage":{"prompt_tokens":300,"completion_tokens":20}}

            data: [DONE]

            """;

    private static FakeHttpServer serper;
    private static FakeHttpServer openAi;

    @DynamicPropertySource
    static void providerProperties(DynamicPropertyRegistry registry) {
        try {
            serper = FakeHttpServer.json(200, SERPER_BODY);
            openAi = FakeHttpServer.sse(ANSWER_BODY);
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
        registry.add("app.providers.openai.api-key", () -> "test-key");
        registry.add("app.providers.openai.base-url", openAi::baseUrl);
        registry.add("app.searchproviders.serper.api-key", () -> "serper-key");
        registry.add("app.searchproviders.serper.base-url", serper::baseUrl);
        registry.add("app.search.provider", () -> "serper");
    }

    @BeforeEach
    void setUp() {
        resetDatabase();
        seedOpenAiModel();
    }

    @Test
    void answersWithRealProviderSourcesAndCitations() throws Exception {
        String token = registerAndGetToken("searcher@example.com");

        String response = mockMvc.perform(post("/api/v1/search")
                        .header("Authorization", bearer(token))
                        .contentType(APPLICATION_JSON)
                        .content("{\"query\":\"spring boot 3.4 changes\",\"modelKey\":\"gpt-4o-mini\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sources.length()").value(2))
                .andExpect(jsonPath("$.data.citations.length()").value(2))
                .andExpect(jsonPath("$.data.provider").value("serper"))
                .andExpect(jsonPath("$.data.relatedQuestions[0]").value("spring boot 3.4 migration guide"))
                .andReturn().getResponse().getContentAsString();

        JsonNode data = objectMapper.readTree(response).path("data");
        assertThat(data.path("answer").asText()).contains("[1]").contains("[2]");
        assertThat(data.path("sources").get(0).path("domain").asText()).isEqualTo("spring.io");
        assertThat(data.path("sources").get(0).path("faviconUrl").asText()).contains("spring.io");
        assertThat(data.path("citations").get(0).path("marker").asInt()).isEqualTo(1);
        assertThat(data.path("citations").get(0).path("url").asText())
                .isEqualTo("https://spring.io/blog/spring-boot-3-4");

        String conversationId = data.path("conversationId").asText();

        // Search history is independent from chat history.
        mockMvc.perform(get("/api/v1/search/history").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].resultCount").value(2))
                .andExpect(jsonPath("$.data[0].status").value("COMPLETED"));

        mockMvc.perform(get("/api/v1/chat/conversations").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));

        mockMvc.perform(get("/api/v1/search/history/" + conversationId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sources.length()").value(2))
                .andExpect(jsonPath("$.data.messages.length()").value(2));

        mockMvc.perform(get("/api/v1/search/history/" + conversationId + "/sources")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].title").value("Spring Boot 3.4 released"));

        // Tool execution is recorded for the search provider call.
        Integer toolExecutions = jdbcTemplate.queryForObject(
                "select count(*) from tool_executions where tool_name = 'web_search' and status = 'SUCCESS'",
                Integer.class);
        assertThat(toolExecutions).isEqualTo(1);

        mockMvc.perform(delete("/api/v1/search/history/" + conversationId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/search/history").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void hidesSearchHistoryFromOtherUsers() throws Exception {
        String owner = registerAndGetToken("searchowner@example.com");
        String response = mockMvc.perform(post("/api/v1/search")
                        .header("Authorization", bearer(owner))
                        .contentType(APPLICATION_JSON)
                        .content("{\"query\":\"spring boot 3.4\",\"modelKey\":\"gpt-4o-mini\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String conversationId = objectMapper.readTree(response).path("data").path("conversationId").asText();

        String stranger = registerAndGetToken("searchstranger@example.com");
        mockMvc.perform(get("/api/v1/search/history/" + conversationId)
                        .header("Authorization", bearer(stranger)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/search/history/" + conversationId + "/sources")
                        .header("Authorization", bearer(stranger)))
                .andExpect(status().isNotFound());
    }

    @Test
    void streamsASearchAnswer() throws Exception {
        String token = registerAndGetToken("searchstream@example.com");

        var result = mockMvc.perform(post("/api/v1/search/stream")
                        .header("Authorization", bearer(token))
                        .contentType(APPLICATION_JSON)
                        .content("{\"query\":\"spring boot 3.4\",\"modelKey\":\"gpt-4o-mini\"}"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .request().asyncStarted())
                .andReturn();
        result.getAsyncResult(20_000);

        String body = result.getResponse().getContentAsString();
        assertThat(body).contains("search_start").contains("spring.io").contains("virtual thread").contains("done");
    }
}
