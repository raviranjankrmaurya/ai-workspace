package com.ratvic.security;

import com.ratvic.config.RateLimitProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

@Configuration
public class RateLimiterConfig {

    @Bean
    public RateLimiter rateLimiter(RateLimitProperties properties,
                                   ObjectProvider<StringRedisTemplate> redisTemplateProvider) {
        StringRedisTemplate template = redisTemplateProvider.getIfAvailable();
        if (properties.redisEnabled() && template != null) {
            return new RedisRateLimiter(template);
        }
        return new InMemoryRateLimiter();
    }
}
