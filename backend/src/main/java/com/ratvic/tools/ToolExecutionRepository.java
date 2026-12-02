package com.ratvic.tools;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ToolExecutionRepository extends JpaRepository<ToolExecution, UUID> {

    List<ToolExecution> findByConversationIdOrderByCreatedAtAsc(UUID conversationId);
}
