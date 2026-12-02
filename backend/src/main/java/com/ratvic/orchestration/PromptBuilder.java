package com.ratvic.orchestration;

import com.ratvic.message.Message;
import com.ratvic.message.MessageRole;
import com.ratvic.provider.ChatMessage;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class PromptBuilder {

    static final String DEFAULT_SYSTEM_PROMPT = """
            You are Ratvic, a precise and helpful assistant.
            Answer directly. Use Markdown for structure and fenced code blocks with a language tag for code.
            If you do not know something, say so instead of guessing.
            """;

    /**
     * System prompt for a grounded turn: the retrieved pages are the only allowed sources, and every
     * claim must carry its [n] marker so the UI can link it back.
     */
    public static String groundedSystemPrompt(List<com.ratvic.search.dto.SourceResponse> sources) {
        StringBuilder prompt = new StringBuilder("""
                You are Ratvic. Answer the user's question using ONLY the numbered web sources below.
                Cite every claim that comes from a source with its number in square brackets, e.g. [1] or [2][3].
                Never invent sources, URLs or facts. If the sources do not answer the question, say so plainly
                and answer only from general knowledge, clearly marked as such.
                Keep the answer focused: a short direct answer first, then supporting detail. Use Markdown.

                Sources:
                """);
        for (var source : sources) {
            prompt.append('[').append(source.index()).append("] ").append(source.title())
                    .append(" — ").append(source.url()).append('\n')
                    .append(source.snippet() == null ? "" : source.snippet()).append("\n\n");
        }
        return prompt.toString();
    }

    public List<ChatMessage> fromHistory(List<Message> messages) {
        List<ChatMessage> prompt = new ArrayList<>();
        for (Message message : messages) {
            if (message.getContent() == null || message.getContent().isBlank()) {
                continue;
            }
            if (message.getRole() == MessageRole.USER) {
                prompt.add(ChatMessage.user(message.getContent()));
            } else if (message.getRole() == MessageRole.ASSISTANT) {
                prompt.add(ChatMessage.assistant(message.getContent()));
            }
        }
        return prompt;
    }
}
