package com.ratvic.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.search")
public record SearchProperties(String provider, int maxResults, int snippetMaxChars, int answerMaxTokens) {
}
