package com.ratvic.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

class RedisUrlNormalizerTest {

    private final RedisUrlNormalizer normalizer = new RedisUrlNormalizer();

    private MockEnvironment env(String url) {
        MockEnvironment environment = new MockEnvironment();
        environment.setProperty("REDIS_URL", url);
        return environment;
    }

    @Test
    void translatesAnUpstashStyleTlsUrl() {
        MockEnvironment environment = env("rediss://default:secret-pass@eu1-example.upstash.io:6379");

        normalizer.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty("spring.data.redis.host")).isEqualTo("eu1-example.upstash.io");
        assertThat(environment.getProperty("spring.data.redis.port")).isEqualTo("6379");
        assertThat(environment.getProperty("spring.data.redis.password")).isEqualTo("secret-pass");
        assertThat(environment.getProperty("spring.data.redis.ssl.enabled")).isEqualTo("true");
        // "default" is Redis' built-in user; sending it as an ACL user breaks older servers.
        assertThat(environment.getProperty("spring.data.redis.username")).isNull();
    }

    @Test
    void keepsAnExplicitUserAndDatabase() {
        MockEnvironment environment = env("redis://ratvic:p%40ss@cache.internal:6380/2");

        normalizer.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty("spring.data.redis.username")).isEqualTo("ratvic");
        assertThat(environment.getProperty("spring.data.redis.password")).isEqualTo("p@ss");
        assertThat(environment.getProperty("spring.data.redis.database")).isEqualTo("2");
        assertThat(environment.getProperty("spring.data.redis.ssl.enabled")).isEqualTo("false");
    }

    @Test
    void ignoresHostPortOnlyUrlsAndMissingValues() {
        MockEnvironment plain = env("https://example.com");
        normalizer.postProcessEnvironment(plain, new SpringApplication());
        assertThat(plain.getProperty("spring.data.redis.host")).isNull();

        MockEnvironment empty = new MockEnvironment();
        normalizer.postProcessEnvironment(empty, new SpringApplication());
        assertThat(empty.getProperty("spring.data.redis.host")).isNull();
    }
}
