package com.ratvic.artifacts;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ArtifactRepository extends JpaRepository<Artifact, UUID> {

    List<Artifact> findByUserIdAndConversationIdOrderByCreatedAtAsc(UUID userId, UUID conversationId);

    List<Artifact> findByUserIdOrderByCreatedAtDesc(UUID userId);

    Optional<Artifact> findByIdAndUserId(UUID id, UUID userId);
}
