package com.ratvic.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

class DatabaseUrlNormalizerTest {

    private final DatabaseUrlNormalizer normalizer = new DatabaseUrlNormalizer();

    private MockEnvironment env(String url) {
        MockEnvironment environment = new MockEnvironment();
        environment.setProperty("DATABASE_URL", url);
        return environment;
    }

    @Test
    void translatesAPlatformConnectionString() {
        MockEnvironment environment = env("postgres://ratvic:s3cret@db.internal:5432/ratvic?sslmode=require");

        normalizer.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty("spring.datasource.url"))
                .isEqualTo("jdbc:postgresql://db.internal:5432/ratvic?sslmode=require");
        assertThat(environment.getProperty("spring.datasource.username")).isEqualTo("ratvic");
        assertThat(environment.getProperty("spring.datasource.password")).isEqualTo("s3cret");
    }

    @Test
    void defaultsThePortAndDecodesCredentials() {
        MockEnvironment environment = env("postgresql://user%40corp:p%40ss@db.internal/ratvic");

        normalizer.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty("spring.datasource.url"))
                .isEqualTo("jdbc:postgresql://db.internal:5432/ratvic");
        assertThat(environment.getProperty("spring.datasource.username")).isEqualTo("user@corp");
        assertThat(environment.getProperty("spring.datasource.password")).isEqualTo("p@ss");
    }

    @Test
    void keepsNeonStyleParameters() {
        MockEnvironment environment = env(
                "postgresql://neondb_owner:npg_secret@ep-cool-name-123456.eu-central-1.aws.neon.tech/neondb"
                        + "?sslmode=require&channel_binding=require");

        normalizer.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty("spring.datasource.url"))
                .isEqualTo("jdbc:postgresql://ep-cool-name-123456.eu-central-1.aws.neon.tech:5432/neondb"
                        + "?sslmode=require&channel_binding=require");
        assertThat(environment.getProperty("spring.datasource.username")).isEqualTo("neondb_owner");
        assertThat(environment.getProperty("spring.datasource.password")).isEqualTo("npg_secret");
    }

    @Test
    void leavesJdbcUrlsAlone() {
        MockEnvironment environment = env("jdbc:postgresql://localhost:5432/ratvic");

        normalizer.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty("spring.datasource.url")).isNull();
    }

    @Test
    void ignoresMissingUrl() {
        MockEnvironment environment = new MockEnvironment();

        normalizer.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty("spring.datasource.url")).isNull();
    }
}
