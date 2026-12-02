package com.ratvic.search.dto;

import com.ratvic.search.SearchResult;

public record SourceResponse(
        int index,
        String title,
        String url,
        String domain,
        String snippet,
        String faviconUrl,
        String publishedAt,
        String thumbnailUrl,
        String mediaUrl) {

    public static SourceResponse from(SearchResult result) {
        return new SourceResponse(
                result.getPosition(),
                result.getTitle(),
                result.getUrl(),
                result.getDomain(),
                result.getSnippet(),
                result.getFaviconUrl(),
                result.getPublishedAt(),
                result.getThumbnailUrl(),
                result.getMediaUrl());
    }
}
