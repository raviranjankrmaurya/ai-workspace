package com.ratvic.search;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "search_sessions")
public class SearchSession {

    @Id
    private UUID id;

    @Column(name = "conversation_id", nullable = false)
    private UUID conversationId;

    @Column(name = "message_id")
    private UUID messageId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(nullable = false, length = 2000)
    private String query;

    @Column(nullable = false, length = 60)
    private String provider;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SearchStatus status = SearchStatus.RUNNING;

    @Column(name = "result_count", nullable = false)
    private int resultCount;

    @Column(name = "latency_ms")
    private Long latencyMs;

    @Column(name = "related_questions", columnDefinition = "text")
    private String relatedQuestions;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    protected SearchSession() {
    }

    public SearchSession(UUID conversationId, UUID userId, String query, String provider, int resultCount,
                         Long latencyMs, String relatedQuestionsJson) {
        this(conversationId, null, userId, query, provider, resultCount, latencyMs, relatedQuestionsJson);
    }

    public SearchSession(UUID conversationId, UUID messageId, UUID userId, String query, String provider,
                         int resultCount, Long latencyMs, String relatedQuestionsJson) {
        this.id = UUID.randomUUID();
        this.conversationId = conversationId;
        this.messageId = messageId;
        this.userId = userId;
        this.query = query;
        this.provider = provider;
        this.resultCount = resultCount;
        this.latencyMs = latencyMs;
        this.relatedQuestions = relatedQuestionsJson;
    }

    @PrePersist
    void onCreate() {
        if (id == null) {
            id = UUID.randomUUID();
        }
        createdAt = Instant.now();
    }

    public void complete() {
        this.status = SearchStatus.COMPLETED;
        this.completedAt = Instant.now();
    }

    public void fail() {
        this.status = SearchStatus.FAILED;
        this.completedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getMessageId() {
        return messageId;
    }

    public UUID getConversationId() {
        return conversationId;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getQuery() {
        return query;
    }

    public String getProvider() {
        return provider;
    }

    public SearchStatus getStatus() {
        return status;
    }

    public int getResultCount() {
        return resultCount;
    }

    public Long getLatencyMs() {
        return latencyMs;
    }

    public String getRelatedQuestions() {
        return relatedQuestions;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
