package com.ratvic.cache;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class InMemoryCacheServiceTest {

    private final CacheService cache = new InMemoryCacheService(new ObjectMapper());

    record Payload(String name, List<Integer> values) {
    }

    @Test
    void storesAndReadsJsonValues() {
        cache.put("k1", new Payload("models", List.of(1, 2, 3)), Duration.ofMinutes(1));

        Payload read = cache.get("k1", Payload.class).orElseThrow();
        assertThat(read.name()).isEqualTo("models");
        assertThat(read.values()).containsExactly(1, 2, 3);
    }

    @Test
    void expiresEntriesAfterTheTtl() throws InterruptedException {
        cache.put("k2", Map.of("a", 1), Duration.ofMillis(50));
        assertThat(cache.get("k2", Map.class)).isPresent();

        Thread.sleep(120);
        assertThat(cache.get("k2", Map.class)).isEmpty();
    }

    @Test
    void evictsOnDemand() {
        cache.put("k3", "value", Duration.ofMinutes(1));
        cache.evict("k3");
        assertThat(cache.get("k3", String.class)).isEmpty();
    }

    @Test
    void reportsItsBackend() {
        assertThat(cache.isShared()).isFalse();
        assertThat(cache.describe()).startsWith("in-memory");
    }
}
