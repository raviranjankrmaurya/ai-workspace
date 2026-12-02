package com.ratvic.conversation.dto;

import com.ratvic.citations.dto.CitationResponse;
import com.ratvic.message.dto.MessageResponse;

import java.util.List;

public record ConversationDetail(ConversationSummary conversation, List<MessageResponse> messages,
                                 List<CitationResponse> citations) {

    public ConversationDetail(ConversationSummary conversation, List<MessageResponse> messages) {
        this(conversation, messages, List.of());
    }
}
