package com.ratvic.search.dto;

import com.ratvic.citations.dto.CitationResponse;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record SearchAnswerResponse(
        UUID conversationId,
        UUID sessionId,
        UUID messageId,
        String query,
        String answer,
        String modelKey,
        String provider,
        List<SourceResponse> sources,
        List<CitationResponse> citations,
        List<String> relatedQuestions,
        Instant createdAt) {
}
