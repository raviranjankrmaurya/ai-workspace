package com.ratvic.user;

import com.ratvic.common.exception.BadRequestException;
import com.ratvic.common.exception.NotFoundException;
import com.ratvic.provider.ProviderRegistry;
import com.ratvic.security.KeyEncryptionService;
import com.ratvic.user.dto.UserKeyResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/** Bring-your-own-key storage. Keys are encrypted at rest and only a hint is ever returned. */
@Service
public class UserKeyService {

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
    public UserKeyResponse save(UUID userId, String providerKey, String apiKey) {
        String provider = normaliseProvider(providerKey);
        if (!providerRegistry.supports(provider)) {
            throw new BadRequestException("Unknown provider: " + providerKey);
        }
        String trimmed = apiKey == null ? "" : apiKey.trim();
        if (trimmed.length() < 8) {
            throw new BadRequestException("That API key looks too short. Paste the full key.");
        }
        UserProviderKey entity = repository.findByUserIdAndProviderKey(userId, provider)
                .map(existing -> {
                    existing.rotate(encryptionService.encrypt(trimmed), KeyEncryptionService.hint(trimmed));
                    return existing;
                })
                .orElseGet(() -> new UserProviderKey(userId, provider,
                        encryptionService.encrypt(trimmed), KeyEncryptionService.hint(trimmed)));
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

    /** True when the user has stored their own key for this provider. */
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

    private String normaliseProvider(String providerKey) {
        if (providerKey == null || providerKey.isBlank()) {
            throw new BadRequestException("A provider is required.");
        }
        return providerKey.trim().toLowerCase(Locale.ROOT);
    }
}
