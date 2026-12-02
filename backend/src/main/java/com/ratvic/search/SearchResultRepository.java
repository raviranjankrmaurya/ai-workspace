package com.ratvic.search;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface SearchResultRepository extends JpaRepository<SearchResult, UUID> {

    List<SearchResult> findBySessionIdOrderByPositionAsc(UUID sessionId);
}
