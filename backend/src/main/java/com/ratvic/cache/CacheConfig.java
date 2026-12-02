package com.ratvic.cache;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ratvic.config.CacheProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

@Configuration
public class CacheConfig {

    @Bean
    public CacheService cacheService(CacheProperties properties,
                                     ObjectProvider<StringRedisTemplate> redisTemplateProvider,
                                     ObjectMapper objectMapper) {
        StringRedisTemplate template = redisTemplateProvider.getIfAvailable();
        if (properties.redisEnabled() && template != null) {
            return new RedisCacheService(template, objectMapper);
        }
        return new InMemoryCacheService(objectMapper);
    }
}
