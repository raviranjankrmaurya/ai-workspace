package com.ratvic.cache;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/** Shared cache. Redis failures degrade to a miss instead of failing the request. */
public class RedisCacheService implements CacheService {

    private static final Logger log = LoggerFactory.getLogger(RedisCacheService.class);
    private static final String PREFIX = "ratvic:cache:";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public RedisCacheService(StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public <T> Optional<T> get(String key, Class<T> type) {
        try {
            String json = redisTemplate.opsForValue().get(PREFIX + key);
            if (json == null) {
                return Optional.empty();
            }
            return Optional.ofNullable(objectMapper.readValue(json, type));
        } catch (Exception ex) {
            log.debug("Cache read failed for {}: {}", key, ex.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public void put(String key, Object value, Duration ttl) {
        try {
            redisTemplate.opsForValue().set(PREFIX + key, objectMapper.writeValueAsString(value), ttl.toMillis(),
                    TimeUnit.MILLISECONDS);
        } catch (Exception ex) {
            log.debug("Cache write failed for {}: {}", key, ex.getMessage());
        }
    }

    @Override
    public void evict(String key) {
        try {
            redisTemplate.delete(PREFIX + key);
        } catch (RuntimeException ex) {
            log.debug("Cache evict failed for {}: {}", key, ex.getMessage());
        }
    }

    @Override
    public boolean isShared() {
        return true;
    }

    @Override
    public String describe() {
        return "redis";
    }
}
