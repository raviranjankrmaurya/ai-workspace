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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ChatStreamingIntegrationTest extends IntegrationTestSupport {

    private static final String SSE_BODY = """
            data: {"choices":[{"delta":{"content":"Hello"},"finish_reason":null}]}

            data: {"choices":[{"delta":{"content":", world"},"finish_reason":null}]}

            data: {"choices":[{"delta":{},"finish_reason":"stop"}],"usage":{"prompt_tokens":12,"completion_tokens":4}}

            data: [DONE]

            """;

    private static FakeHttpServer openAi;

    @DynamicPropertySource
    static void providerProperties(DynamicPropertyRegistry registry) {
        try {
            openAi = FakeHttpServer.sse(SSE_BODY);
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
        registry.add("app.providers.openai.api-key", () -> "test-key");
        registry.add("app.providers.openai.base-url", openAi::baseUrl);
    }

    @BeforeEach
    void setUp() {
        resetDatabase();
        seedOpenAiModel();
    }

    private String createConversation(String token) throws Exception {
        String response = mockMvc.perform(post("/api/v1/chat/conversations")
                        .header("Authorization", bearer(token))
                        .contentType(APPLICATION_JSON)
                        .content("{\"title\":\"New chat\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).path("data").path("id").asText();
    }

    @Test
    void streamsAnAnswerAndPersistsIt() throws Exception {
        String token = registerAndGetToken("streamer@example.com");
        String conversationId = createConversation(token);

        MvcResult result = mockMvc.perform(post("/api/v1/chat/conversations/" + conversationId + "/stream")
                        .header("Authorization", bearer(token))
                        .contentType(APPLICATION_JSON)
                        .content("{\"content\":\"Say hello\",\"modelKey\":\"gpt-4o-mini\"}"))
                .andExpect(request().asyncStarted())
                .andReturn();

        result.getAsyncResult(20_000);
        String body = result.getResponse().getContentAsString();
        assertThat(body).contains("message_start").contains("Hello").contains(", world").contains("done");

        String detail = mockMvc.perform(get("/api/v1/chat/conversations/" + conversationId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode messages = objectMapper.readTree(detail).path("data").path("messages");
        assertThat(messages).hasSize(2);
        assertThat(messages.get(0).path("role").asText()).isEqualTo("USER");
        assertThat(messages.get(1).path("role").asText()).isEqualTo("ASSISTANT");
        assertThat(messages.get(1).path("content").asText()).isEqualTo("Hello, world");
        assertThat(messages.get(1).path("status").asText()).isEqualTo("COMPLETE");
        assertThat(messages.get(1).path("outputTokens").asInt()).isEqualTo(4);

        // The conversation title is derived from the first user message.
        JsonNode conversation = objectMapper.readTree(detail).path("data").path("conversation");
        assertThat(conversation.path("title").asText()).isEqualTo("Say hello");
    }

    @Test
    void regeneratesAnAssistantMessage() throws Exception {
        String token = registerAndGetToken("regen@example.com");
        String conversationId = createConversation(token);

        MvcResult first = mockMvc.perform(post("/api/v1/chat/conversations/" + conversationId + "/stream")
                        .header("Authorization", bearer(token))
                        .contentType(APPLICATION_JSON)
                        .content("{\"content\":\"Say hello\",\"modelKey\":\"gpt-4o-mini\"}"))
                .andExpect(request().asyncStarted())
                .andReturn();
        first.getAsyncResult(20_000);

        String detail = mockMvc.perform(get("/api/v1/chat/conversations/" + conversationId)
                        .header("Authorization", bearer(token)))
                .andReturn().getResponse().getContentAsString();
        String assistantId = objectMapper.readTree(detail).path("data").path("messages").get(1).path("id").asText();

        MvcResult regenerated = mockMvc.perform(post("/api/v1/chat/messages/" + assistantId + "/regenerate")
                        .header("Authorization", bearer(token))
                        .contentType(APPLICATION_JSON)
                        .content("{\"modelKey\":\"gpt-4o-mini\"}"))
                .andExpect(request().asyncStarted())
                .andReturn();
        regenerated.getAsyncResult(20_000);
        assertThat(regenerated.getResponse().getContentAsString()).contains("done");

        String after = mockMvc.perform(get("/api/v1/chat/conversations/" + conversationId)
                        .header("Authorization", bearer(token)))
                .andReturn().getResponse().getContentAsString();
        JsonNode messages = objectMapper.readTree(after).path("data").path("messages");
        assertThat(messages).hasSize(2);
        assertThat(messages.get(1).path("content").asText()).isEqualTo("Hello, world");
        assertThat(messages.get(1).path("id").asText()).isNotEqualTo(assistantId);
    }

    @Test
    void editsAUserMessageAndGeneratesANewReply() throws Exception {
        String token = registerAndGetToken("editor@example.com");
        String conversationId = createConversation(token);

        MvcResult first = mockMvc.perform(post("/api/v1/chat/conversations/" + conversationId + "/stream")
                        .header("Authorization", bearer(token))
                        .contentType(APPLICATION_JSON)
                        .content("{\"content\":\"Say hello\",\"modelKey\":\"gpt-4o-mini\"}"))
                .andExpect(request().asyncStarted())
                .andReturn();
        first.getAsyncResult(20_000);

        String detail = mockMvc.perform(get("/api/v1/chat/conversations/" + conversationId)
                        .header("Authorization", bearer(token)))
                .andReturn().getResponse().getContentAsString();
        JsonNode messages = objectMapper.readTree(detail).path("data").path("messages");
        String userId = messages.get(0).path("id").asText();
        String assistantId = messages.get(1).path("id").asText();

        mockMvc.perform(patch("/api/v1/chat/messages/" + userId)
                        .header("Authorization", bearer(token))
                        .contentType(APPLICATION_JSON)
                        .content("{\"content\":\"Say hello differently\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").value("Say hello differently"));

        // Assistant messages cannot be edited.
        mockMvc.perform(patch("/api/v1/chat/messages/" + assistantId)
                        .header("Authorization", bearer(token))
                        .contentType(APPLICATION_JSON)
                        .content("{\"content\":\"nope\"}"))
                .andExpect(status().isBadRequest());

        MvcResult continued = mockMvc.perform(post("/api/v1/chat/messages/" + userId + "/continue")
                        .header("Authorization", bearer(token))
                        .contentType(APPLICATION_JSON)
                        .content("{\"modelKey\":\"gpt-4o-mini\"}"))
                .andExpect(request().asyncStarted())
                .andReturn();
        continued.getAsyncResult(20_000);
        assertThat(continued.getResponse().getContentAsString()).contains("done");

        String after = mockMvc.perform(get("/api/v1/chat/conversations/" + conversationId)
                        .header("Authorization", bearer(token)))
                .andReturn().getResponse().getContentAsString();
        JsonNode afterMessages = objectMapper.readTree(after).path("data").path("messages");
        assertThat(afterMessages).hasSize(2);
        assertThat(afterMessages.get(0).path("content").asText()).isEqualTo("Say hello differently");
        assertThat(afterMessages.get(1).path("id").asText()).isNotEqualTo(assistantId);
        assertThat(afterMessages.get(1).path("content").asText()).isEqualTo("Hello, world");
    }

    @Test
    void rejectsConversationsFromOtherUsers() throws Exception {
        String owner = registerAndGetToken("owner3@example.com");
        String conversationId = createConversation(owner);
        String stranger = registerAndGetToken("stranger3@example.com");

        mockMvc.perform(post("/api/v1/chat/conversations/" + conversationId + "/stream")
                        .header("Authorization", bearer(stranger))
                        .contentType(APPLICATION_JSON)
                        .content("{\"content\":\"hello\",\"modelKey\":\"gpt-4o-mini\"}"))
                .andExpect(status().isNotFound());
    }
}
