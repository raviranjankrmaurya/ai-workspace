package com.ratvic.citations.dto;

import com.ratvic.citations.Citation;

import java.util.UUID;

public record CitationResponse(UUID messageId, int marker, int sourceIndex, String title, String url,
                               String domain) {

    public static CitationResponse from(Citation citation) {
        return new CitationResponse(
                citation.getMessageId(),
                citation.getMarkerIndex(),
                citation.getSearchResult().getPosition(),
                citation.getSearchResult().getTitle(),
                citation.getSearchResult().getUrl(),
                citation.getSearchResult().getDomain());
    }
}
