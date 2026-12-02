package com.ratvic.orchestration;

import com.ratvic.message.Message;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Keeps prompts inside a token budget without a tokenizer dependency.
 *
 * <p>Estimation uses the widely used ~4 characters per token approximation, which is good enough
 * for trimming history. Newest messages are kept first and the oldest are dropped, so the current
 * turn always survives.</p>
 */
@Component
public class TokenBudget {

    private static final int CHARS_PER_TOKEN = 4;

    public static int estimateTokens(String text) {
        if (text == null || text.isBlank()) {
            return 0;
        }
        return (int) Math.ceil(text.length() / (double) CHARS_PER_TOKEN);
    }

    /** Returns the newest messages (chronological order) that fit the budget. */
    public List<Message> trim(List<Message> chronological, int budgetTokens) {
        if (chronological == null || chronological.isEmpty()) {
            return List.of();
        }
        Deque<Message> kept = new ArrayDeque<>();
        int used = 0;
        for (int i = chronological.size() - 1; i >= 0; i--) {
            Message message = chronological.get(i);
            int cost = estimateTokens(message.getContent()) + 4;
            if (used + cost > budgetTokens && !kept.isEmpty()) {
                break;
            }
            kept.addFirst(message);
            used += cost;
        }
        return new ArrayList<>(kept);
    }
}
