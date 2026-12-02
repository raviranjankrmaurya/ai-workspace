package com.ratvic.search.dto;

import com.ratvic.citations.dto.CitationResponse;
import com.ratvic.conversation.dto.ConversationSummary;
import com.ratvic.message.dto.MessageResponse;

import java.util.List;

public record SearchDetailResponse(
        ConversationSummary conversation,
        String query,
        String provider,
        String status,
        Long latencyMs,
        List<String> relatedQuestions,
        List<MessageResponse> messages,
        List<SourceResponse> sources,
        List<CitationResponse> citations) {
}
