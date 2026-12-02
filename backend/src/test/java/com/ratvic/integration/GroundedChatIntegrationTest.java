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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Perplexity-style grounding: web search inside a chat turn, with stored citations. */
class GroundedChatIntegrationTest extends IntegrationTestSupport {

    private static final String SERPER_BODY = """
            {"organic":[
              {"title":"Spring Boot 3.4 released","link":"https://spring.io/blog/3-4",
               "snippet":"Virtual threads are supported."},
              {"title":"Docs","link":"https://docs.spring.io","snippet":"Reference guide."}
            ]}
            """;

    private static final String ANSWER_BODY = """
            data: {"choices":[{"delta":{"content":"Virtual threads are supported in 3.4 [1]."},"finish_reason":null}]}

            data: {"choices":[{"delta":{},"finish_reason":"stop"}],"usage":{"prompt_tokens":40,"completion_tokens":9}}

            data: [DONE]

            """;

    private static FakeHttpServer serper;
    private static FakeHttpServer openAi;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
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
    void groundsAChatTurnInWebResultsAndStoresCitations() throws Exception {
        String token = registerAndGetToken("grounded@example.com");
        String conversation = mockMvc.perform(post("/api/v1/chat/conversations")
                        .header("Authorization", bearer(token))
                        .contentType(APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String conversationId = objectMapper.readTree(conversation).path("data").path("id").asText();

        MvcResult result = mockMvc.perform(post("/api/v1/chat/conversations/" + conversationId + "/stream")
                        .header("Authorization", bearer(token))
                        .contentType(APPLICATION_JSON)
                        .content("{\"content\":\"does spring boot 3.4 support virtual threads\","
                                + "\"modelKey\":\"gpt-4o-mini\",\"webSearch\":true}"))
                .andExpect(request().asyncStarted())
                .andReturn();
        result.getAsyncResult(20_000);

        String stream = result.getResponse().getContentAsString();
        assertThat(stream).contains("message_start").contains("sources")
                .contains("spring.io").contains("Virtual threads are supported");

        String detail = mockMvc.perform(get("/api/v1/chat/conversations/" + conversationId)
                        .header("Authorization", bearer(token)))
                .andReturn().getResponse().getContentAsString();
        JsonNode messages = objectMapper.readTree(detail).path("data").path("messages");
        assertThat(messages).hasSize(2);
        assertThat(messages.get(1).path("content").asText()).contains("[1]");

        Integer citations = jdbcTemplate.queryForObject("select count(*) from citations", Integer.class);
        assertThat(citations).isEqualTo(1);
        Integer sessions = jdbcTemplate.queryForObject(
                "select count(*) from search_sessions where conversation_id = ?::uuid", Integer.class,
                conversationId);
        assertThat(sessions).isEqualTo(1);
        Integer toolRuns = jdbcTemplate.queryForObject(
                "select count(*) from tool_executions where tool_name = 'web_search' and status = 'SUCCESS'",
                Integer.class);
        assertThat(toolRuns).isEqualTo(1);
    }

    @Test
    void ungroundedTurnsDoNotCallSearch() throws Exception {
        String token = registerAndGetToken("plain@example.com");
        String conversation = mockMvc.perform(post("/api/v1/chat/conversations")
                        .header("Authorization", bearer(token))
                        .contentType(APPLICATION_JSON)
                        .content("{}"))
                .andReturn().getResponse().getContentAsString();
        String conversationId = objectMapper.readTree(conversation).path("data").path("id").asText();

        MvcResult result = mockMvc.perform(post("/api/v1/chat/conversations/" + conversationId + "/stream")
                        .header("Authorization", bearer(token))
                        .contentType(APPLICATION_JSON)
                        .content("{\"content\":\"hello\",\"modelKey\":\"gpt-4o-mini\"}"))
                .andExpect(request().asyncStarted())
                .andReturn();
        result.getAsyncResult(20_000);

        assertThat(result.getResponse().getContentAsString()).doesNotContain("\"sources\"");
        Integer sessions = jdbcTemplate.queryForObject("select count(*) from search_sessions", Integer.class);
        assertThat(sessions).isZero();
    }
}
