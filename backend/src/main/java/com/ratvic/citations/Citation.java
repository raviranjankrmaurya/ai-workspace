package com.ratvic.citations;

import com.ratvic.search.SearchResult;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "citations")
public class Citation {

    @Id
    private UUID id;

    @Column(name = "message_id", nullable = false)
    private UUID messageId;

    @OnDelete(action = OnDeleteAction.CASCADE)
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "search_result_id", nullable = false)
    private SearchResult searchResult;

    @Column(name = "marker_index", nullable = false)
    private int markerIndex;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Citation() {
    }

    public Citation(UUID messageId, SearchResult searchResult, int markerIndex) {
        this.id = UUID.randomUUID();
        this.messageId = messageId;
        this.searchResult = searchResult;
        this.markerIndex = markerIndex;
    }

    @PrePersist
    void onCreate() {
        if (id == null) {
            id = UUID.randomUUID();
        }
        createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getMessageId() {
        return messageId;
    }

    public SearchResult getSearchResult() {
        return searchResult;
    }

    public int getMarkerIndex() {
        return markerIndex;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
