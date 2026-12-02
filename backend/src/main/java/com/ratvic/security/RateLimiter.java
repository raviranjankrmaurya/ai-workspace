package com.ratvic.security;

import java.time.Duration;

/** Fixed-window rate limiter. Implementations may be in-memory or shared via Redis. */
public interface RateLimiter {

    boolean tryAcquire(String key, int limit, Duration window);
}
