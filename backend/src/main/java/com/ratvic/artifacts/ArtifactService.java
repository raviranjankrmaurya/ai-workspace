package com.ratvic.artifacts;

import com.ratvic.artifacts.document.DocumentFormat;
import com.ratvic.artifacts.dto.ArtifactResponse;
import com.ratvic.artifacts.storage.StorageService;
import com.ratvic.common.exception.BadRequestException;
import com.ratvic.common.exception.NotFoundException;
import com.ratvic.config.ArtifactProperties;
import com.ratvic.config.StorageProperties;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class ArtifactService {

    private final ArtifactRepository artifactRepository;
    private final StorageService storageService;
    private final ArtifactLinkSigner linkSigner;
    private final ArtifactProperties artifactProperties;
    private final StorageProperties storageProperties;

    public ArtifactService(ArtifactRepository artifactRepository,
                           StorageService storageService,
                           ArtifactLinkSigner linkSigner,
                           ArtifactProperties artifactProperties,
                           StorageProperties storageProperties) {
        this.artifactRepository = artifactRepository;
        this.storageService = storageService;
        this.linkSigner = linkSigner;
        this.artifactProperties = artifactProperties;
        this.storageProperties = storageProperties;
    }

    @Transactional
    public Artifact create(UUID userId, UUID conversationId, UUID messageId, DocumentFormat format,
                           String title, byte[] bytes, String previewHtml) {
        return store(userId, conversationId, messageId, format.kind(), title, format.mimeType(),
                format.extension(), bytes, previewHtml);
    }

    @Transactional
    public Artifact store(UUID userId, UUID conversationId, UUID messageId, ArtifactKind kind, String title,
                          String mimeType, String extension, byte[] bytes, String previewHtml) {
        if (bytes == null || bytes.length == 0) {
            throw new BadRequestException("The artifact has no content.");
        }
        if (bytes.length > storageProperties.maxBytes()) {
            throw new BadRequestException("The artifact exceeds the " + (storageProperties.maxBytes() / 1_048_576)
                    + " MB limit.");
        }
        String safeTitle = title == null || title.isBlank() ? "Untitled" : title.trim();
        String storageKey = Instant.now().atZone(java.time.ZoneOffset.UTC).format(DateTimeFormatter.ofPattern("yyyy/MM"))
                + "/" + UUID.randomUUID() + "." + extension;
        storageService.put(storageKey, bytes);
        Artifact artifact = new Artifact(userId, conversationId, messageId, kind, safeTitle,
                fileNameFor(safeTitle, extension), mimeType, bytes.length, storageKey, previewHtml);
        return artifactRepository.save(artifact);
    }

    @Transactional(readOnly = true)
    public Artifact requireOwned(UUID userId, UUID artifactId) {
        return artifactRepository.findByIdAndUserId(artifactId, userId)
                .orElseThrow(() -> new NotFoundException("Artifact not found."));
    }

    @Transactional(readOnly = true)
    public List<ArtifactResponse> list(UUID userId, UUID conversationId) {
        List<Artifact> artifacts = conversationId == null
                ? artifactRepository.findByUserIdOrderByCreatedAtDesc(userId)
                : artifactRepository.findByUserIdAndConversationIdOrderByCreatedAtAsc(userId, conversationId);
        return artifacts.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ArtifactResponse response(UUID userId, UUID artifactId) {
        return toResponse(requireOwned(userId, artifactId));
    }

    public byte[] content(Artifact artifact) {
        return storageService.get(artifact.getStorageKey());
    }

    /** Signed, expiring URL usable by {@code <img>}, {@code <iframe>} and {@code <video>} tags. */
    public String contentUrl(Artifact artifact) {
        Instant expiresAt = Instant.now().plus(artifactProperties.linkTtlOrDefault());
        String token = linkSigner.sign(artifact.getId(), artifact.getUserId(), expiresAt);
        return "/api/v1/artifacts/" + artifact.getId() + "/content?token=" + token;
    }

    public ArtifactResponse toResponse(Artifact artifact) {
        String contentUrl = contentUrl(artifact);
        String previewUrl = artifact.getPreviewHtml() == null ? null : contentUrl + "&variant=preview";
        return ArtifactResponse.from(artifact, contentUrl, previewUrl);
    }

    private String fileNameFor(String title, String extension) {
        String slug = title.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-|-$)", "");
        if (slug.isBlank()) {
            slug = "ratvic-document";
        }
        return slug.length() > 80 ? slug.substring(0, 80) + "." + extension : slug + "." + extension;
    }

    public byte[] previewBytes(Artifact artifact) {
        return artifact.getPreviewHtml() == null ? null
                : artifact.getPreviewHtml().getBytes(StandardCharsets.UTF_8);
    }
}
