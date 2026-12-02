package com.ratvic.cache;

import java.time.Duration;
import java.util.Optional;

/**
 * Small JSON cache abstraction. Implementations are interchangeable: a shared Redis
 * store for multi-instance deployments, or an in-process store for single-node runs.
 */
public interface CacheService {

    <T> Optional<T> get(String key, Class<T> type);

    void put(String key, Object value, Duration ttl);

    void evict(String key);

    /** True when the cache is shared across instances. */
    boolean isShared();

    String describe();
}
