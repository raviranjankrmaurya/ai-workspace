package com.ratvic.search;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SearchSessionRepository extends JpaRepository<SearchSession, UUID> {

    Optional<SearchSession> findFirstByConversationIdOrderByCreatedAtDesc(UUID conversationId);

    List<SearchSession> findByConversationIdOrderByCreatedAtAsc(UUID conversationId);
}
