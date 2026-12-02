package com.ratvic.citations;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CitationServiceTest {

    @Test
    void extractsDistinctMarkersInOrder() {
        String answer = "Spring Boot 3.4 ships virtual threads [1]. See also [2] and again [1]. Ignore [99].";
        assertThat(CitationService.extractMarkers(answer)).containsExactly(1, 2, 99);
    }

    @Test
    void returnsEmptyForAnswersWithoutMarkers() {
        assertThat(CitationService.extractMarkers("No citations here.")).isEmpty();
        assertThat(CitationService.extractMarkers(null)).isEmpty();
    }
}
