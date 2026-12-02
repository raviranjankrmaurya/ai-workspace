package com.ratvic.message.dto;

import com.ratvic.message.Message;

import java.time.Instant;
import java.util.UUID;

public record MessageResponse(
        UUID id,
        String role,
        String content,
        String modelKey,
        String status,
        Integer inputTokens,
        Integer outputTokens,
        String finishReason,
        String errorMessage,
        Instant createdAt) {

    public static MessageResponse from(Message message) {
        return new MessageResponse(
                message.getId(),
                message.getRole().name(),
                message.getContent(),
                message.getModelKey(),
                message.getStatus().name(),
                message.getInputTokens(),
                message.getOutputTokens(),
                message.getFinishReason(),
                message.getErrorMessage(),
                message.getCreatedAt());
    }
}
