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
 * Managed platforms hand out {@code postgres://user:pass@host:port/db} while JDBC needs
 * {@code jdbc:postgresql://host:port/db} plus separate credentials. This post-processor translates the
 * former into the three Spring properties, so the same image runs locally and on Render/Heroku/Railway
 * without a bespoke start command.
 *
 * <p>A value that already starts with {@code jdbc:} is left untouched, as are explicit
 * {@code spring.datasource.*} settings.</p>
 */
public class DatabaseUrlNormalizer implements EnvironmentPostProcessor, Ordered {

    private static final String SOURCE_NAME = "normalizedDatabaseUrl";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        String raw = firstNonBlank(
                environment.getProperty("DATABASE_URL"),
                System.getenv("DATABASE_URL"));
        if (raw == null) {
            return;
        }
        String trimmed = raw.trim();
        if (!trimmed.startsWith("postgres://") && !trimmed.startsWith("postgresql://")) {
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

        int port = uri.getPort() == -1 ? 5432 : uri.getPort();
        String database = uri.getPath() == null ? "" : uri.getPath().replaceFirst("^/", "");
        StringBuilder jdbc = new StringBuilder("jdbc:postgresql://")
                .append(uri.getHost()).append(':').append(port);
        if (!database.isBlank()) {
            jdbc.append('/').append(database);
        }
        String query = uri.getRawQuery();
        if (query != null && !query.isBlank()) {
            jdbc.append('?').append(query);
        }

        Map<String, Object> overrides = new LinkedHashMap<>();
        if (environment.getProperty("spring.datasource.url") == null
                || environment.getProperty("spring.datasource.url", "").startsWith("postgres")) {
            overrides.put("spring.datasource.url", jdbc.toString());
        }
        String userInfo = uri.getRawUserInfo();
        if (userInfo != null && !userInfo.isBlank()) {
            String[] parts = userInfo.split(":", 2);
            overrides.put("spring.datasource.username", decode(parts[0]));
            if (parts.length > 1) {
                overrides.put("spring.datasource.password", decode(parts[1]));
            }
        }
        if (!overrides.isEmpty()) {
            environment.getPropertySources().addFirst(new MapPropertySource(SOURCE_NAME, overrides));
        }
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
        return Ordered.HIGHEST_PRECEDENCE + 10;
    }
}
