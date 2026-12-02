package com.ratvic.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.storage")
public record StorageProperties(String localDir, long maxArtifactBytes) {

    public String localDirOrDefault() {
        return localDir == null || localDir.isBlank() ? "./data/artifacts" : localDir;
    }

    public long maxBytes() {
        return maxArtifactBytes <= 0 ? 25L * 1024 * 1024 : maxArtifactBytes;
    }
}
