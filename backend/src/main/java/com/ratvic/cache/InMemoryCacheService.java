package com.ratvic.cache;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Single-instance fallback. Values are stored as JSON so behaviour matches Redis. */
public class InMemoryCacheService implements CacheService {

    private static final Logger log = LoggerFactory.getLogger(InMemoryCacheService.class);
    private static final int MAX_ENTRIES = 5_000;

    private record Entry(String json, Instant expiresAt) {
    }

    private final Map<String, Entry> store = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper;

    public InMemoryCacheService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public <T> Optional<T> get(String key, Class<T> type) {
        Entry entry = store.get(key);
        if (entry == null) {
            return Optional.empty();
        }
        if (entry.expiresAt().isBefore(Instant.now())) {
            store.remove(key);
            return Optional.empty();
        }
        try {
            return Optional.ofNullable(objectMapper.readValue(entry.json(), type));
        } catch (Exception ex) {
            log.warn("Cache value for {} could not be deserialized; evicting", key);
            store.remove(key);
            return Optional.empty();
        }
    }

    @Override
    public void put(String key, Object value, Duration ttl) {
        if (store.size() > MAX_ENTRIES) {
            Instant now = Instant.now();
            store.entrySet().removeIf(entry -> entry.getValue().expiresAt().isBefore(now));
            if (store.size() > MAX_ENTRIES) {
                store.clear();
            }
        }
        try {
            store.put(key, new Entry(objectMapper.writeValueAsString(value), Instant.now().plus(ttl)));
        } catch (Exception ex) {
            log.warn("Cache value for {} could not be serialized", key);
        }
    }

    @Override
    public void evict(String key) {
        store.remove(key);
    }

    @Override
    public boolean isShared() {
        return false;
    }

    @Override
    public String describe() {
        return "in-memory (" + store.size() + " entries)";
    }
}
