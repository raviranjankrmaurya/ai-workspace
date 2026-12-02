package com.ratvic.search.provider;

import reactor.core.publisher.Mono;

/** Contract for a permitted, official web search API. No scraping. */
public interface SearchProvider {

    String key();

    String displayName();

    boolean isConfigured();

    /**
     * Retrieves results for one vertical.
     *
     * @throws com.ratvic.common.exception.BadRequestException when the provider does not
     *         support the requested vertical
     */
    Mono<SearchProviderResult> search(SearchQuery query, SearchVertical vertical);

    default Mono<SearchProviderResult> search(SearchQuery query) {
        return search(query, SearchVertical.WEB);
    }
}
