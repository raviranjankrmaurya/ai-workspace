package com.ratvic.integration;

import com.ratvic.support.IntegrationTestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ConversationOwnershipIntegrationTest extends IntegrationTestSupport {

    @BeforeEach
    void setUp() {
        resetDatabase();
    }

    private String createChat(String token) throws Exception {
        String response = mockMvc.perform(post("/api/v1/chat/conversations")
                        .header("Authorization", bearer(token))
                        .contentType(APPLICATION_JSON)
                        .content("{\"title\":\"Learn Rust\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).path("data").path("id").asText();
    }

    @Test
    void keepsChatAndSearchHistoriesSeparate() throws Exception {
        String token = registerAndGetToken("histories@example.com");
        String chatId = createChat(token);

        UUID searchId = UUID.randomUUID();
        UUID userId = UUID.fromString(jdbcTemplate.queryForObject(
                "select id from users where email = ?", String.class, "histories@example.com"));
        jdbcTemplate.update("""
                insert into conversations (id, user_id, conversation_type, title, model_key, pinned, archived,
                                           created_at, updated_at)
                values (?,?,?,?,?,false,false,current_timestamp,current_timestamp)
                """, searchId, userId, "AI_SEARCH", "Spring Boot updates", null);

        String chatHistory = mockMvc.perform(get("/api/v1/chat/conversations")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode chats = objectMapper.readTree(chatHistory).path("data");
        assertThat(chats).hasSize(1);
        assertThat(chats.get(0).path("id").asText()).isEqualTo(chatId);

        String allHistory = mockMvc.perform(get("/api/v1/conversations").param("type", "AI_SEARCH")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode searches = objectMapper.readTree(allHistory).path("data");
        assertThat(searches).hasSize(1);
        assertThat(searches.get(0).path("title").asText()).isEqualTo("Spring Boot updates");

        // A search conversation is not readable through the chat API.
        mockMvc.perform(get("/api/v1/chat/conversations/" + searchId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void preventsAccessToAnotherUsersConversation() throws Exception {
        String ownerToken = registerAndGetToken("owner@example.com");
        String chatId = createChat(ownerToken);
        String strangerToken = registerAndGetToken("stranger@example.com");

        mockMvc.perform(get("/api/v1/chat/conversations/" + chatId)
                        .header("Authorization", bearer(strangerToken)))
                .andExpect(status().isNotFound());

        mockMvc.perform(patch("/api/v1/chat/conversations/" + chatId)
                        .header("Authorization", bearer(strangerToken))
                        .contentType(APPLICATION_JSON)
                        .content("{\"title\":\"Hijacked\"}"))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/v1/chat/conversations/" + chatId)
                        .header("Authorization", bearer(strangerToken)))
                .andExpect(status().isNotFound());
    }

    @Test
    void renamesAndDeletesOwnConversations() throws Exception {
        String token = registerAndGetToken("crud@example.com");
        String chatId = createChat(token);

        mockMvc.perform(patch("/api/v1/chat/conversations/" + chatId)
                        .header("Authorization", bearer(token))
                        .contentType(APPLICATION_JSON)
                        .content("{\"title\":\"Rust ownership\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Rust ownership"));

        mockMvc.perform(delete("/api/v1/chat/conversations/" + chatId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/chat/conversations/" + chatId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isNotFound());
    }
}
