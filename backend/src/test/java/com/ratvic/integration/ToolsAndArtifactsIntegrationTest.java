package com.ratvic.integration;

import com.ratvic.support.IntegrationTestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Document generation and the artifact viewer work without any AI or search credentials. */
class ToolsAndArtifactsIntegrationTest extends IntegrationTestSupport {

    @BeforeEach
    void setUp() {
        resetDatabase();
    }

    @Test
    void listsTheToolCatalog() throws Exception {
        String token = registerAndGetToken("tools@example.com");

        mockMvc.perform(get("/api/v1/tools").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.name=='web_search')]").exists())
                .andExpect(jsonPath("$.data[?(@.name=='image_search')]").exists())
                .andExpect(jsonPath("$.data[?(@.name=='document_create')]").exists())
                .andExpect(jsonPath("$.data[?(@.name=='pdf_read')]").exists())
                .andExpect(jsonPath("$.data[?(@.name=='web_page')]").exists());
    }

    @Test
    void createsAPdfArtifactAndServesItThroughASignedLink() throws Exception {
        String token = registerAndGetToken("docs@example.com");

        String body = """
                {"format":"pdf","title":"Ratvic report","subtitle":"Generated in a test",
                 "sections":[{"heading":"Summary","paragraphs":["Streaming works."],
                              "bullets":["Cache is Redis backed","Tools live in their own files"]}]}
                """;
        String response = mockMvc.perform(post("/api/v1/tools/document_create")
                        .header("Authorization", bearer(token))
                        .contentType(APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.success").value(true))
                .andExpect(jsonPath("$.data.data.kind").value("PDF"))
                .andReturn().getResponse().getContentAsString();

        JsonNode data = objectMapper.readTree(response).path("data").path("data");
        String artifactId = data.path("artifactId").asText();
        String contentUrl = data.path("contentUrl").asText();
        assertThat(artifactId).isNotBlank();
        assertThat(contentUrl).contains("/api/v1/artifacts/" + artifactId + "/content?token=");

        mockMvc.perform(get("/api/v1/artifacts/" + artifactId).header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.kind").value("PDF"))
                .andExpect(jsonPath("$.data.hasPreview").value(true));

        // The signed link works without an Authorization header (media tags cannot send one).
        byte[] pdf = mockMvc.perform(get(contentUrl))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(new String(pdf, 0, 4, java.nio.charset.StandardCharsets.ISO_8859_1)).isEqualTo("%PDF");

        // A tampered token is rejected.
        mockMvc.perform(get(contentUrl.replace("token=", "token=x")))
                .andExpect(status().isNotFound());
    }

    @Test
    void supportsDocxAndPptxWithHtmlPreview() throws Exception {
        String token = registerAndGetToken("office@example.com");

        for (String format : new String[]{"docx", "pptx"}) {
            String body = """
                    {"format":"%s","title":"%s deck","sections":[{"heading":"One","bullets":["first","second"]}]}
                    """.formatted(format, format);
            String response = mockMvc.perform(post("/api/v1/tools/document_create")
                            .header("Authorization", bearer(token))
                            .contentType(APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.success").value(true))
                    .andReturn().getResponse().getContentAsString();
            String contentUrl = objectMapper.readTree(response).path("data").path("data")
                    .path("contentUrl").asText();

            String preview = mockMvc.perform(get(contentUrl + "&variant=preview"))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            assertThat(preview).contains(format + " deck");
        }
    }

    @Test
    void keepsArtifactsPrivateToTheirOwner() throws Exception {
        String owner = registerAndGetToken("artowner@example.com");
        String response = mockMvc.perform(post("/api/v1/tools/document_create")
                        .header("Authorization", bearer(owner))
                        .contentType(APPLICATION_JSON)
                        .content("{\"format\":\"html\",\"title\":\"Private\","
                                + "\"sections\":[{\"heading\":\"S\",\"paragraphs\":[\"body\"]}]}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String artifactId = objectMapper.readTree(response).path("data").path("data").path("artifactId").asText();

        String stranger = registerAndGetToken("artstranger@example.com");
        mockMvc.perform(get("/api/v1/artifacts/" + artifactId).header("Authorization", bearer(stranger)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/artifacts").header("Authorization", bearer(stranger)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void exportsAConversationIntoAPdf() throws Exception {
        String token = registerAndGetToken("exporter@example.com");
        String conversation = mockMvc.perform(post("/api/v1/chat/conversations")
                        .header("Authorization", bearer(token))
                        .contentType(APPLICATION_JSON)
                        .content("{\"title\":\"Export me\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String conversationId = objectMapper.readTree(conversation).path("data").path("id").asText();

        // An assistant answer is required before a document can be produced.
        mockMvc.perform(post("/api/v1/chat/conversations/" + conversationId + "/export?format=pdf")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest());

        UUID conversationUuid = UUID.fromString(conversationId);
        jdbcTemplate.update("""
                insert into messages (id, conversation_id, role, content, status, created_at, updated_at)
                values (?,?,?,?,?,current_timestamp,current_timestamp)
                """, UUID.randomUUID(), conversationUuid, "ASSISTANT",
                "## Summary\nVirtual threads are stable.\n- faster\n- simpler", "COMPLETE");

        String response = mockMvc.perform(post("/api/v1/chat/conversations/" + conversationId + "/export?format=pdf")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.kind").value("PDF"))
                .andExpect(jsonPath("$.data.conversationId").value(conversationId))
                .andReturn().getResponse().getContentAsString();

        String contentUrl = objectMapper.readTree(response).path("data").path("contentUrl").asText();
        byte[] pdf = mockMvc.perform(get(contentUrl))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(new String(pdf, 0, 4, java.nio.charset.StandardCharsets.ISO_8859_1)).isEqualTo("%PDF");

        mockMvc.perform(get("/api/v1/artifacts?conversationId=" + conversationId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));
    }

    @Test
    void rejectsUnknownToolsAndBadFormats() throws Exception {
        String token = registerAndGetToken("bad@example.com");

        mockMvc.perform(post("/api/v1/tools/nope")
                        .header("Authorization", bearer(token))
                        .contentType(APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        // A tool that runs but rejects its arguments reports failure in the payload, not as a 400:
        // the transport succeeded, the capability refused the input.
        mockMvc.perform(post("/api/v1/tools/document_create")
                        .header("Authorization", bearer(token))
                        .contentType(APPLICATION_JSON)
                        .content("{\"format\":\"exe\",\"title\":\"x\",\"sections\":[]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.success").value(false))
                .andExpect(jsonPath("$.data.error").value(
                        org.hamcrest.Matchers.containsString("Unsupported document format")));
    }
}
