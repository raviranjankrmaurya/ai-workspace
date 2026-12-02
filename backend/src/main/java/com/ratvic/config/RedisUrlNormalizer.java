package com.ratvic.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Managed Redis providers (Upstash, Redis Cloud, Railway, Render Key Value) hand out a single
 * {@code redis://} or {@code rediss://} URL, while Spring Boot wants host, port, credentials and TLS
 * separately. This translates the URL so one env var is enough.
 *
 * <p>Explicit {@code REDIS_HOST}/{@code REDIS_PORT} settings win: they are only filled in when absent.</p>
 */
public class RedisUrlNormalizer implements EnvironmentPostProcessor, Ordered {

    private static final String SOURCE_NAME = "normalizedRedisUrl";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        String raw = firstNonBlank(environment.getProperty("REDIS_URL"), System.getenv("REDIS_URL"));
        if (raw == null) {
            return;
        }
        String trimmed = raw.trim();
        if (!trimmed.startsWith("redis://") && !trimmed.startsWith("rediss://")) {
            return;
        }

        URI uri;
        try {
            uri = URI.create(trimmed);
        } catch (IllegalArgumentException ex) {
            return;
        }
        if (uri.getHost() == null) {
            return;
        }

        Map<String, Object> props = new LinkedHashMap<>();
        props.put("spring.data.redis.host", uri.getHost());
        if (uri.getPort() != -1) {
            props.put("spring.data.redis.port", String.valueOf(uri.getPort()));
        }
        props.put("spring.data.redis.ssl.enabled", String.valueOf("rediss".equalsIgnoreCase(uri.getScheme())));

        String userInfo = uri.getRawUserInfo();
        if (userInfo != null && !userInfo.isBlank()) {
            String[] parts = userInfo.split(":", 2);
            String username = decode(parts[0]);
            if (!username.isBlank() && !"default".equals(username)) {
                props.put("spring.data.redis.username", username);
            }
            if (parts.length > 1 && !parts[1].isBlank()) {
                props.put("spring.data.redis.password", decode(parts[1]));
            }
        }
        String path = uri.getPath();
        if (path != null && path.length() > 1) {
            String database = path.replaceFirst("^/", "");
            if (!database.isBlank()) {
                props.put("spring.data.redis.database", database);
            }
        }

        environment.getPropertySources().addFirst(new MapPropertySource(SOURCE_NAME, props));
    }

    private static String decode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 11;
    }
}
