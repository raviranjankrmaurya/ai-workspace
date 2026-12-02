package com.ratvic.search.provider;

import java.util.List;

public record SearchProviderResult(List<SearchResultItem> items, List<String> relatedQuestions) {
}
