package com.ratvic.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "model_configurations")
public class ModelConfiguration {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "provider_id", nullable = false)
    private ModelProvider provider;

    @Column(name = "model_key", nullable = false, unique = true, length = 120)
    private String modelKey;

    @Column(name = "display_name", nullable = false, length = 160)
    private String displayName;

    @Column(name = "context_window", nullable = false)
    private int contextWindow;

    @Column(name = "max_output_tokens", nullable = false)
    private int maxOutputTokens;

    @Column(name = "input_cost_per_million", precision = 10, scale = 4)
    private BigDecimal inputCostPerMillion;

    @Column(name = "output_cost_per_million", precision = 10, scale = 4)
    private BigDecimal outputCostPerMillion;

    @Column(length = 200)
    private String capabilities;

    @Column(nullable = false, length = 20)
    private String tier = "BALANCED";

    @Column(name = "supports_streaming", nullable = false)
    private boolean supportsStreaming = true;

    @Column(name = "supports_tools", nullable = false)
    private boolean supportsTools;

    @Column(name = "is_default", nullable = false)
    private boolean defaultModel;

    @Column(nullable = false)
    private boolean enabled = true;

    protected ModelConfiguration() {
    }

    public List<String> capabilityList() {
        if (capabilities == null || capabilities.isBlank()) {
            return List.of();
        }
        return Arrays.stream(capabilities.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    public UUID getId() {
        return id;
    }

    public ModelProvider getProvider() {
        return provider;
    }

    public String getModelKey() {
        return modelKey;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getContextWindow() {
        return contextWindow;
    }

    public int getMaxOutputTokens() {
        return maxOutputTokens;
    }

    public BigDecimal getInputCostPerMillion() {
        return inputCostPerMillion;
    }

    public BigDecimal getOutputCostPerMillion() {
        return outputCostPerMillion;
    }

    public String getCapabilities() {
        return capabilities;
    }

    public String getTier() {
        return tier;
    }

    public boolean isSupportsStreaming() {
        return supportsStreaming;
    }

    public boolean isSupportsTools() {
        return supportsTools;
    }

    public boolean isDefaultModel() {
        return defaultModel;
    }

    public boolean isEnabled() {
        return enabled;
    }
}
