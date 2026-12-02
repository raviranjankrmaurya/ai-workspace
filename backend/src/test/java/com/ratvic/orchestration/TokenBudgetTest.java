package com.ratvic.orchestration;

import com.ratvic.conversation.Conversation;
import com.ratvic.conversation.ConversationType;
import com.ratvic.message.Message;
import com.ratvic.message.MessageRole;
import com.ratvic.message.MessageStatus;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class TokenBudgetTest {

    private final TokenBudget budget = new TokenBudget();

    private Message message(String content) {
        Conversation conversation = new Conversation(UUID.randomUUID(), ConversationType.AI_CHAT, "t", null);
        return new Message(conversation, MessageRole.USER, content, null, MessageStatus.COMPLETE);
    }

    @Test
    void keepsTheNewestMessagesWithinBudget() {
        List<Message> history = new ArrayList<>();
        history.add(message("a".repeat(400)));
        history.add(message("b".repeat(400)));
        history.add(message("current question"));

        List<Message> kept = budget.trim(history, 120);

        assertThat(kept).isNotEmpty();
        assertThat(kept.get(kept.size() - 1).getContent()).isEqualTo("current question");
        assertThat(kept.size()).isLessThan(history.size());
    }

    @Test
    void keepsEverythingWhenItFits() {
        List<Message> history = List.of(message("hi"), message("there"));
        assertThat(budget.trim(history, 1000)).hasSize(2);
    }

    @Test
    void estimatesTokensFromCharacters() {
        assertThat(TokenBudget.estimateTokens("")).isZero();
        assertThat(TokenBudget.estimateTokens("abcd")).isEqualTo(1);
        assertThat(TokenBudget.estimateTokens("a".repeat(400))).isEqualTo(100);
    }
}
