package com.ratvic.citations;

import com.ratvic.citations.dto.CitationResponse;
import com.ratvic.search.SearchResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class CitationService {

    private static final Pattern MARKER = Pattern.compile("\\[(\\d{1,2})]");

    private final CitationRepository citationRepository;

    public CitationService(CitationRepository citationRepository) {
        this.citationRepository = citationRepository;
    }

    /** Extracts distinct 1-based source markers such as {@code [2]} from an answer. */
    public static List<Integer> extractMarkers(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        Set<Integer> markers = new LinkedHashSet<>();
        Matcher matcher = MARKER.matcher(text);
        while (matcher.find()) {
            markers.add(Integer.parseInt(matcher.group(1)));
        }
        return new ArrayList<>(markers);
    }

    /** Persists the citations referenced by the answer text, ignoring out-of-range markers. */
    @Transactional
    public List<CitationResponse> persist(UUID messageId, String answer, List<SearchResult> results) {
        Map<Integer, SearchResult> byPosition = results.stream()
                .collect(Collectors.toMap(SearchResult::getPosition, Function.identity(), (a, b) -> a));
        List<Citation> citations = new ArrayList<>();
        for (Integer marker : extractMarkers(answer)) {
            SearchResult result = byPosition.get(marker);
            if (result != null) {
                citations.add(new Citation(messageId, result, marker));
            }
        }
        if (citations.isEmpty()) {
            return List.of();
        }
        return citationRepository.saveAll(citations).stream().map(CitationResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<CitationResponse> forMessage(UUID messageId) {
        return citationRepository.findByMessageIdOrderByMarkerIndexAsc(messageId).stream()
                .map(CitationResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CitationResponse> forMessages(List<UUID> messageIds) {
        if (messageIds.isEmpty()) {
            return List.of();
        }
        return citationRepository.findByMessageIdIn(messageIds).stream()
                .map(CitationResponse::from)
                .toList();
    }
}
