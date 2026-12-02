package com.ratvic.search;

import jakarta.persistence.Column;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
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
@Table(name = "search_results")
public class SearchResult {

    @Id
    private UUID id;

    @OnDelete(action = OnDeleteAction.CASCADE)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "search_session_id", nullable = false)
    private SearchSession session;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false, length = 500)
    private String title;

    @Column(nullable = false, length = 2000)
    private String url;

    @Column(nullable = false, length = 255)
    private String domain;

    @Column(columnDefinition = "text")
    private String snippet;

    @Column(name = "published_at", length = 80)
    private String publishedAt;

    @Column(name = "favicon_url", length = 500)
    private String faviconUrl;

    @Column(name = "relevance_score")
    private Double relevanceScore;

    @Column(name = "thumbnail_url", length = 1000)
    private String thumbnailUrl;

    @Column(name = "media_url", length = 2000)
    private String mediaUrl;

    @Column(name = "retrieved_at", nullable = false)
    private Instant retrievedAt;

    protected SearchResult() {
    }

    public SearchResult(SearchSession session, int position, String title, String url, String domain,
                        String snippet, String publishedAt, String faviconUrl, Double relevanceScore,
                        String thumbnailUrl, String mediaUrl) {
        this.id = UUID.randomUUID();
        this.session = session;
        this.position = position;
        this.title = title;
        this.url = url;
        this.domain = domain;
        this.snippet = snippet;
        this.publishedAt = publishedAt;
        this.faviconUrl = faviconUrl;
        this.relevanceScore = relevanceScore;
        this.thumbnailUrl = thumbnailUrl;
        this.mediaUrl = mediaUrl;
    }

    @PrePersist
    void onCreate() {
        if (id == null) {
            id = UUID.randomUUID();
        }
        retrievedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public SearchSession getSession() {
        return session;
    }

    public int getPosition() {
        return position;
    }

    public String getTitle() {
        return title;
    }

    public String getUrl() {
        return url;
    }

    public String getDomain() {
        return domain;
    }

    public String getSnippet() {
        return snippet;
    }

    public String getPublishedAt() {
        return publishedAt;
    }

    public String getFaviconUrl() {
        return faviconUrl;
    }

    public Double getRelevanceScore() {
        return relevanceScore;
    }

    public String getThumbnailUrl() {
        return thumbnailUrl;
    }

    public String getMediaUrl() {
        return mediaUrl;
    }

    public Instant getRetrievedAt() {
        return retrievedAt;
    }
}
