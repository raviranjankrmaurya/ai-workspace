package com.ratvic.security;

import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

/** Shared limiter for multi-replica deployments. Falls back to allowing the call if Redis fails. */
public class RedisRateLimiter implements RateLimiter {

    private final StringRedisTemplate redisTemplate;

    public RedisRateLimiter(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public boolean tryAcquire(String key, int limit, Duration window) {
        try {
            String redisKey = "ratelimit:" + key;
            Long count = redisTemplate.opsForValue().increment(redisKey);
            if (count != null && count == 1L) {
                redisTemplate.expire(redisKey, window.toMillis(), TimeUnit.MILLISECONDS);
            }
            return count == null || count <= limit;
        } catch (RuntimeException ex) {
            return true;
        }
    }
}
