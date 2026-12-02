package com.ratvic.tools.dto;

import com.ratvic.search.provider.SearchResultItem;

/** UI-friendly projection of a provider result. */
public record SearchHit(
        int index,
        String title,
        String url,
        String domain,
        String snippet,
        String publishedAt,
        String thumbnailUrl,
        String mediaUrl) {

    public static SearchHit from(int index, SearchResultItem item) {
        return new SearchHit(index, item.title(), item.url(), domainOf(item.url()), item.snippet(),
                item.publishedAt(), item.thumbnailUrl(), item.mediaUrl());
    }

    static String domainOf(String url) {
        try {
            String host = java.net.URI.create(url).getHost();
            if (host == null) {
                return "";
            }
            return host.startsWith("www.") ? host.substring(4) : host;
        } catch (RuntimeException ex) {
            return "";
        }
    }
}
