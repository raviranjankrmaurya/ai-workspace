package com.ratvic.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.searchproviders")
public record SearchProvidersProperties(ProviderSettings tavily, ProviderSettings brave, ProviderSettings serper) {
}
