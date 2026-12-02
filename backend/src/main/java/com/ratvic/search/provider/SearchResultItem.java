package com.ratvic.search.provider;

/**
 * Normalized search hit, provider independent.
 *
 * @param url          canonical link (page for web/news, image or video file for media verticals)
 * @param thumbnailUrl preview image when the provider supplies one
 * @param mediaUrl     direct media URL (image or video) when it differs from {@code url}
 */
public record SearchResultItem(
        String title,
        String url,
        String snippet,
        String publishedAt,
        Double score,
        String thumbnailUrl,
        String mediaUrl) {

    public SearchResultItem(String title, String url, String snippet, String publishedAt, Double score) {
        this(title, url, snippet, publishedAt, score, null, null);
    }
}
