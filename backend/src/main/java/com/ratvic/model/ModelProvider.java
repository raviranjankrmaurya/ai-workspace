package com.ratvic.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "model_providers")
public class ModelProvider {

    @Id
    private UUID id;

    @Column(name = "provider_key", nullable = false, unique = true, length = 60)
    private String key;

    @Column(name = "display_name", nullable = false, length = 120)
    private String displayName;

    @Column(nullable = false)
    private boolean enabled = true;

    protected ModelProvider() {
    }

    public ModelProvider(String key, String displayName, boolean enabled) {
        this.id = UUID.randomUUID();
        this.key = key;
        this.displayName = displayName;
        this.enabled = enabled;
    }

    public UUID getId() {
        return id;
    }

    public String getKey() {
        return key;
    }

    public String getDisplayName() {
        return displayName;
    }

    public boolean isEnabled() {
        return enabled;
    }
}
