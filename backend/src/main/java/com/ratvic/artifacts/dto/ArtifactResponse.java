package com.ratvic.artifacts.dto;

import com.ratvic.artifacts.Artifact;

import java.time.Instant;
import java.util.UUID;

public record ArtifactResponse(
        UUID id,
        String kind,
        String title,
        String fileName,
        String mimeType,
        long sizeBytes,
        UUID conversationId,
        UUID messageId,
        boolean inlineViewable,
        boolean hasPreview,
        String contentUrl,
        String previewUrl,
        Instant createdAt) {

    public static ArtifactResponse from(Artifact artifact, String contentUrl, String previewUrl) {
        return new ArtifactResponse(
                artifact.getId(),
                artifact.getKind().name(),
                artifact.getTitle(),
                artifact.getFileName(),
                artifact.getMimeType(),
                artifact.getSizeBytes(),
                artifact.getConversationId(),
                artifact.getMessageId(),
                artifact.getKind().isInlineViewable(),
                artifact.getPreviewHtml() != null && !artifact.getPreviewHtml().isBlank(),
                contentUrl,
                previewUrl,
                artifact.getCreatedAt());
    }
}
