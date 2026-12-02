package com.ratvic.citations;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CitationRepository extends JpaRepository<Citation, UUID> {

    List<Citation> findByMessageIdOrderByMarkerIndexAsc(UUID messageId);

    List<Citation> findByMessageIdIn(List<UUID> messageIds);
}
