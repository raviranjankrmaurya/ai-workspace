package com.ratvic.user;

import com.ratvic.common.exception.BadRequestException;
import com.ratvic.common.exception.NotFoundException;
import com.ratvic.provider.ProviderRegistry;
import com.ratvic.security.KeyEncryptionService;
import com.ratvic.user.dto.UserKeyResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Bring-your-own-key storage. A key can belong to one of the built-in providers or to any
 * OpenAI-compatible endpoint the user supplies (OpenRouter, Together, vLLM, Ollama, ...).
 * Keys are encrypted at rest and only a hint is ever returned.
 */
@Service
public class UserKeyService {

    /** Resolved custom credential for one user. */
    public record CustomCredential(String apiKey, String baseUrl, String modelKey) {
    }

    private final UserProviderKeyRepository repository;
    private final KeyEncryptionService encryptionService;
    private final ProviderRegistry providerRegistry;

    public UserKeyService(UserProviderKeyRepository repository, KeyEncryptionService encryptionService,
                          ProviderRegistry providerRegistry) {
        this.repository = repository;
        this.encryptionService = encryptionService;
        this.providerRegistry = providerRegistry;
    }

    @Transactional
    public UserKeyResponse save(UUID userId, String providerKey, String apiKey, String baseUrl, String modelKey) {
        String provider = normaliseProvider(providerKey);
        boolean builtIn = providerRegistry.supports(provider);
        String trimmedKey = apiKey == null ? "" : apiKey.trim();
        if (trimmedKey.length() < 8) {
            throw new BadRequestException("That API key looks too short. Paste the full key.");
        }

        final String normalisedBaseUrl = builtIn ? null : requireBaseUrl(baseUrl);
        final String normalisedModel = builtIn ? null : requireModel(modelKey);

        UserProviderKey entity = repository.findByUserIdAndProviderKey(userId, provider)
                .map(existing -> {
                    existing.rotate(encryptionService.encrypt(trimmedKey), KeyEncryptionService.hint(trimmedKey),
                            normalisedBaseUrl, normalisedModel);
                    return existing;
                })
                .orElseGet(() -> new UserProviderKey(userId, provider,
                        encryptionService.encrypt(trimmedKey), KeyEncryptionService.hint(trimmedKey),
                        normalisedBaseUrl, normalisedModel));
        repository.save(entity);
        return UserKeyResponse.from(provider, entity, providerRegistry.isConfigured(provider));
    }

    @Transactional
    public void delete(UUID userId, String providerKey) {
        String provider = normaliseProvider(providerKey);
        UserProviderKey entity = repository.findByUserIdAndProviderKey(userId, provider)
                .orElseThrow(() -> new NotFoundException("No key stored for " + provider + "."));
        repository.delete(entity);
    }

    @Transactional(readOnly = true)
    public List<UserKeyResponse> list(UUID userId) {
        return repository.findByUserIdOrderByProviderKeyAsc(userId).stream()
                .map(entity -> UserKeyResponse.from(entity.getProviderKey(), entity,
                        providerRegistry.isConfigured(entity.getProviderKey())))
                .toList();
    }

    /** Custom (user-defined) keys, which also contribute models to that user's catalog. */
    @Transactional(readOnly = true)
    public List<UserProviderKey> customKeys(UUID userId) {
        return repository.findByUserIdOrderByProviderKeyAsc(userId).stream()
                .filter(key -> key.getBaseUrl() != null && !key.getBaseUrl().isBlank())
                .toList();
    }

    @Transactional(readOnly = true)
    public boolean hasKey(UUID userId, String providerKey) {
        if (userId == null || providerKey == null) {
            return false;
        }
        return repository.findByUserIdAndProviderKey(userId, normaliseProvider(providerKey)).isPresent();
    }

    /** Decrypts the user's key and records that it was used. */
    @Transactional
    public Optional<String> resolveApiKey(UUID userId, String providerKey) {
        if (userId == null || providerKey == null) {
            return Optional.empty();
        }
        return repository.findByUserIdAndProviderKey(userId, normaliseProvider(providerKey))
                .map(entity -> {
                    entity.markUsed();
                    repository.save(entity);
                    return encryptionService.decrypt(entity.getEncryptedKey());
                });
    }

    /** Resolves a custom provider credential (base URL + model + key) for one user. */
    @Transactional
    public Optional<CustomCredential> resolveCustom(UUID userId, String providerKey) {
        if (userId == null || providerKey == null) {
            return Optional.empty();
        }
        return repository.findByUserIdAndProviderKey(userId, normaliseProvider(providerKey))
                .filter(entity -> entity.getBaseUrl() != null && !entity.getBaseUrl().isBlank())
                .map(entity -> {
                    entity.markUsed();
                    repository.save(entity);
                    return new CustomCredential(encryptionService.decrypt(entity.getEncryptedKey()),
                            entity.getBaseUrl(), entity.getModelKey());
                });
    }

    private String requireBaseUrl(String baseUrl) {
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new BadRequestException(
                    "A base URL is required for a custom provider, for example https://openrouter.ai/api/v1");
        }
        String trimmed = baseUrl.trim().replaceAll("/$", "");
        try {
            URI uri = URI.create(trimmed);
            if (uri.getScheme() == null || uri.getHost() == null
                    || !(uri.getScheme().equals("http") || uri.getScheme().equals("https"))) {
                throw new BadRequestException("The base URL must start with http:// or https://");
            }
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("That base URL is not valid.");
        }
        return trimmed;
    }

    private String requireModel(String modelKey) {
        if (modelKey == null || modelKey.isBlank()) {
            throw new BadRequestException(
                    "A model id is required for a custom provider, for example meta-llama/llama-3.1-70b-instruct");
        }
        return modelKey.trim();
    }

    private String normaliseProvider(String providerKey) {
        if (providerKey == null || providerKey.isBlank()) {
            throw new BadRequestException("A provider is required.");
        }
        String slug = providerKey.trim().toLowerCase(Locale.ROOT);
        if (!slug.matches("[a-z0-9][a-z0-9._-]{1,39}")) {
            throw new BadRequestException(
                    "Provider names use letters, digits, dots, dashes or underscores (max 40 characters).");
        }
        return slug;
    }
}
