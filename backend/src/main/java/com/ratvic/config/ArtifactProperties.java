package com.ratvic.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("app.artifacts")
public record ArtifactProperties(Duration linkTtl) {

    public Duration linkTtlOrDefault() {
        return linkTtl == null ? Duration.ofHours(2) : linkTtl;
    }
}
