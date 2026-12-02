package com.ratvic.security;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** Single-instance fallback limiter. Not shared across replicas. */
public class InMemoryRateLimiter implements RateLimiter {

    private record Window(AtomicLong counter, Instant expiresAt) {
    }

    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    @Override
    public boolean tryAcquire(String key, int limit, Duration window) {
        Instant now = Instant.now();
        Window current = windows.compute(key, (k, existing) -> {
            if (existing == null || existing.expiresAt().isBefore(now)) {
                return new Window(new AtomicLong(1), now.plus(window));
            }
            existing.counter().incrementAndGet();
            return existing;
        });
        if (windows.size() > 10_000) {
            windows.entrySet().removeIf(entry -> entry.getValue().expiresAt().isBefore(now));
        }
        return current.counter().get() <= limit;
    }
}
