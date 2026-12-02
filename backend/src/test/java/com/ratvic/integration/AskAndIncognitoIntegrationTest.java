package com.ratvic.integration;

import com.ratvic.support.FakeHttpServer;
import com.ratvic.support.IntegrationTestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MvcResult;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The merged ask surface, incognito mode and the discover feed. */
class AskAndIncognitoIntegrationTest extends IntegrationTestSupport {

    private static final String SERPER_BODY = """
            {"organic":[
              {"title":"Spring Boot 3.4 released","link":"https://spring.io/blog/3-4",
               "snippet":"Virtual threads are supported."}
             ],
             "news":[
              {"title":"RBI holds repo rate","link":"https://news.example.com/rbi",
               "snippet":"The central bank kept rates unchanged.","date":"2 hours ago",
               "imageUrl":"https://img.example.com/rbi.jpg"},
              {"title":"ISRO launches test flight","link":"https://news.example.com/isro",
               "snippet":"A reusable booster was tested.","date":"5 hours ago"}
             ]}
            """;

    private static final String ANSWER = """
            data: {"choices":[{"delta":{"content":"Virtual threads are supported [1]."},"finish_reason":null}]}

            data: {"choices":[{"delta":{},"finish_reason":"stop"}],"usage":{"prompt_tokens":30,"completion_tokens":8}}

            data: [DONE]

            """;

    private static FakeHttpServer serper;
    private static FakeHttpServer openAi;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        try {
            serper = FakeHttpServer.json(200, SERPER_BODY);
            openAi = FakeHttpServer.sse(ANSWER);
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

    private String stream(String token, String body) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/ask/stream")
                        .header("Authorization", bearer(token))
                        .contentType(APPLICATION_JSON)
                        .content(body))
                .andExpect(request().asyncStarted())
                .andReturn();
        result.getAsyncResult(20_000);
        return result.getResponse().getContentAsString();
    }

    @Test
    void searchModeCreatesAConversationWithSourcesAndCitations() throws Exception {
        String token = registerAndGetToken("ask@example.com");

        String body = stream(token, "{\"content\":\"does spring boot 3.4 support virtual threads\","
                + "\"mode\":\"SEARCH\",\"modelKey\":\"gpt-4o-mini\"}");

        assertThat(body).contains("message_start").contains("sources").contains("spring.io").contains("done");
        assertThat(jdbcTemplate.queryForObject("select count(*) from conversations", Integer.class)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("select count(*) from messages", Integer.class)).isEqualTo(2);
        assertThat(jdbcTemplate.queryForObject("select count(*) from citations", Integer.class)).isEqualTo(1);

        String conversationId = jdbcTemplate.queryForObject("select id from conversations limit 1", String.class);
        String detail = mockMvc.perform(get("/api/v1/chat/conversations/" + conversationId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.citations.length()").value(1))
                .andReturn().getResponse().getContentAsString();
        JsonNode citations = objectMapper.readTree(detail).path("data").path("citations");
        assertThat(citations.get(0).path("marker").asInt()).isEqualTo(1);
        assertThat(citations.get(0).path("url").asText()).isEqualTo("https://spring.io/blog/3-4");
    }

    @Test
    void chatModeSkipsRetrieval() throws Exception {
        String token = registerAndGetToken("chatmode@example.com");

        String body = stream(token, "{\"content\":\"hello there\",\"mode\":\"CHAT\","
                + "\"modelKey\":\"gpt-4o-mini\"}");

        assertThat(body).doesNotContain("\"sources\"");
        assertThat(jdbcTemplate.queryForObject("select count(*) from search_sessions", Integer.class)).isZero();
        assertThat(jdbcTemplate.queryForObject("select count(*) from tool_executions", Integer.class)).isZero();
    }

    @Test
    void incognitoLeavesNoTraceButStillCitesSources() throws Exception {
        String token = registerAndGetToken("incognito@example.com");

        String body = stream(token, "{\"content\":\"virtual threads?\",\"mode\":\"SEARCH\","
                + "\"incognito\":true,\"modelKey\":\"gpt-4o-mini\"}");

        assertThat(body).contains("message_start").contains("\"incognito\":true").contains("sources")
                .contains("done");

        assertThat(jdbcTemplate.queryForObject("select count(*) from conversations", Integer.class)).isZero();
        assertThat(jdbcTemplate.queryForObject("select count(*) from messages", Integer.class)).isZero();
        assertThat(jdbcTemplate.queryForObject("select count(*) from citations", Integer.class)).isZero();
        assertThat(jdbcTemplate.queryForObject("select count(*) from search_sessions", Integer.class)).isZero();
    }

    @Test
    void discoverReturnsProviderHeadlines() throws Exception {
        String token = registerAndGetToken("discover@example.com");

        mockMvc.perform(get("/api/v1/discover?topic=india&limit=5").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.provider").value("serper"))
                .andExpect(jsonPath("$.data.items.length()").value(2))
                .andExpect(jsonPath("$.data.items[0].title").value("RBI holds repo rate"))
                .andExpect(jsonPath("$.data.items[0].thumbnailUrl").value("https://img.example.com/rbi.jpg"))
                .andExpect(jsonPath("$.data.cached").value(false));

        // Second call is served from cache, so the provider is hit once.
        mockMvc.perform(get("/api/v1/discover?topic=india&limit=5").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.cached").value(true));
    }

    @Test
    void refreshesTheModelCatalog() throws Exception {
        String token = registerAndGetToken("refresh@example.com");

        mockMvc.perform(post("/api/v1/models/refresh").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].available").value(true));
    }
}
