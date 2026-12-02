package com.ratvic.model.dto;

import com.ratvic.model.ModelConfiguration;

import java.util.List;

public record ModelResponse(
        String modelKey,
        String displayName,
        String provider,
        String tier,
        int contextWindow,
        int maxOutputTokens,
        List<String> capabilities,
        boolean supportsStreaming,
        boolean supportsTools,
        boolean isDefault,
        boolean available) {

    public static ModelResponse from(ModelConfiguration config, boolean available) {
        return new ModelResponse(
                config.getModelKey(),
                config.getDisplayName(),
                config.getProvider().getKey(),
                config.getTier(),
                config.getContextWindow(),
                config.getMaxOutputTokens(),
                config.capabilityList(),
                config.isSupportsStreaming(),
                config.isSupportsTools(),
                config.isDefaultModel(),
                available);
    }
}
