package com.ratvic.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * A provider credential owned by one user (bring-your-own-key).
 *
 * <p>The key is stored encrypted (AES-GCM) and only its last four characters are kept in clear text so
 * the UI can show which key is configured. The full value never leaves the backend.</p>
 */
@Entity
@Table(name = "user_provider_keys")
public class UserProviderKey {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "provider_key", nullable = false, length = 60)
    private String providerKey;

    @Column(name = "encrypted_key", nullable = false, columnDefinition = "text")
    private String encryptedKey;

    @Column(name = "key_hint", nullable = false, length = 16)
    private String keyHint;

    /** Only set for custom (user-defined) providers, e.g. https://openrouter.ai/api/v1 */
    @Column(name = "base_url", length = 400)
    private String baseUrl;

    /** Only set for custom providers: the model id sent to that endpoint. */
    @Column(name = "model_key", length = 200)
    private String modelKey;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "last_used_at")
    private Instant lastUsedAt;

    protected UserProviderKey() {
    }

    public UserProviderKey(UUID userId, String providerKey, String encryptedKey, String keyHint,
                           String baseUrl, String modelKey) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.providerKey = providerKey;
        this.encryptedKey = encryptedKey;
        this.keyHint = keyHint;
        this.baseUrl = baseUrl;
        this.modelKey = modelKey;
    }

    @PrePersist
    void onCreate() {
        if (id == null) {
            id = UUID.randomUUID();
        }
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public void rotate(String encryptedKey, String keyHint, String baseUrl, String modelKey) {
        this.encryptedKey = encryptedKey;
        this.keyHint = keyHint;
        this.baseUrl = baseUrl;
        this.modelKey = modelKey;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public String getModelKey() {
        return modelKey;
    }

    public void markUsed() {
        this.lastUsedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getProviderKey() {
        return providerKey;
    }

    public String getEncryptedKey() {
        return encryptedKey;
    }

    public String getKeyHint() {
        return keyHint;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getLastUsedAt() {
        return lastUsedAt;
    }
}
