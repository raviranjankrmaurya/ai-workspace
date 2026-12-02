package com.ratvic.model;

import com.ratvic.cache.CacheService;
import com.ratvic.common.exception.BadRequestException;
import com.ratvic.common.exception.ProviderNotConfiguredException;
import com.ratvic.config.CacheProperties;
import com.ratvic.model.dto.ModelResponse;
import com.ratvic.model.dto.ProviderResponse;
import com.ratvic.provider.AiProvider;
import com.ratvic.provider.ProviderRegistry;
import com.ratvic.provider.ProviderResolver;
import com.ratvic.user.UserKeyService;
import com.ratvic.user.UserProviderKey;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class ModelCatalogService {

    private record ModelList(List<ModelResponse> models) {
    }

    private record ProviderList(List<ProviderResponse> providers) {
    }

    private final ModelConfigurationRepository modelRepository;
    private final ModelProviderRepository providerRepository;
    private final ProviderRegistry providerRegistry;
    private final ProviderResolver providerResolver;
    private final UserKeyService userKeyService;
    private final CacheService cacheService;
    private final CacheProperties cacheProperties;

    public ModelCatalogService(ModelConfigurationRepository modelRepository,
                               ModelProviderRepository providerRepository,
                               ProviderRegistry providerRegistry,
                               ProviderResolver providerResolver,
                               UserKeyService userKeyService,
                               CacheService cacheService,
                               CacheProperties cacheProperties) {
        this.modelRepository = modelRepository;
        this.providerRepository = providerRepository;
        this.providerRegistry = providerRegistry;
        this.providerResolver = providerResolver;
        this.userKeyService = userKeyService;
        this.cacheService = cacheService;
        this.cacheProperties = cacheProperties;
    }

    /**
     * Fingerprint of which providers currently have credentials. It is part of every catalog cache key,
     * so adding an API key and restarting the backend produces a fresh entry instead of serving a stale
     * "not configured" list from Redis.
     */
    private String configFingerprint() {
        String state = providerRegistry.all().stream()
                .map(provider -> provider.key() + "=" + provider.isConfigured())
                .sorted()
                .collect(Collectors.joining(","));
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(state.getBytes(StandardCharsets.UTF_8))).substring(0, 12);
        } catch (Exception ex) {
            return Integer.toHexString(state.hashCode());
        }
    }

    private String modelsKey(boolean onlyAvailable) {
        return "models:" + (onlyAvailable ? "available" : "all") + ":v3:" + configFingerprint();
    }

    private String providersKey() {
        return "providers:v3:" + configFingerprint();
    }

    /** Drops cached catalog entries so a new key or model row shows up immediately. */
    public void refresh() {
        cacheService.evict(modelsKey(true));
        cacheService.evict(modelsKey(false));
        cacheService.evict(providersKey());
        for (AiProvider provider : providerRegistry.all()) {
            cacheService.evict("models:all:v3:" + provider.key());
        }
    }

    @Transactional(readOnly = true)
    public List<ModelResponse> listModels(boolean onlyAvailable) {
        String key = modelsKey(onlyAvailable);
        List<ModelResponse> cached = cacheService.get(key, ModelList.class).map(ModelList::models).orElse(null);
        if (cached != null) {
            return cached;
        }
        List<ModelResponse> models = modelRepository.findByEnabledTrueOrderByDisplayNameAsc().stream()
                .map(config -> ModelResponse.from(config, providerRegistry.isConfigured(config.getProvider().getKey())))
                .filter(model -> !onlyAvailable || model.available())
                .sorted(Comparator.comparing(ModelResponse::displayName))
                .toList();
        cacheService.put(key, new ModelList(models), cacheProperties.modelCatalogTtl());
        return models;
    }

    @Transactional(readOnly = true)
    public List<ProviderResponse> listProviders() {
        String key = providersKey();
        List<ProviderResponse> cached = cacheService.get(key, ProviderList.class)
                .map(ProviderList::providers).orElse(null);
        if (cached != null) {
            return cached;
        }
        List<ProviderResponse> providers = providerRepository.findAll().stream()
                .sorted(Comparator.comparing(ModelProvider::getDisplayName))
                .map(provider -> new ProviderResponse(
                        provider.getKey(),
                        provider.getDisplayName(),
                        providerRegistry.isConfigured(provider.getKey())))
                .toList();
        cacheService.put(key, new ProviderList(providers), cacheProperties.modelCatalogTtl());
        return providers;
    }

    /**
     * Per-user view of the catalog: a model becomes available when either the deployment or the caller
     * has a credential for its provider. The cached base list stays global, the overlay is cheap.
     */
    @Transactional(readOnly = true)
    public List<ModelResponse> listModels(boolean onlyAvailable, java.util.UUID userId) {
        List<ModelResponse> base = listModels(false);
        if (userId == null) {
            return onlyAvailable ? base.stream().filter(ModelResponse::available).toList() : base;
        }
        List<ModelResponse> overlaid = new java.util.ArrayList<>(base.stream()
                .map(model -> {
                    boolean available = model.available() || providerResolver.isAvailable(userId, model.provider());
                    return new ModelResponse(model.modelKey(), model.displayName(), model.provider(), model.tier(),
                            model.contextWindow(), model.maxOutputTokens(), model.capabilities(),
                            model.supportsStreaming(), model.supportsTools(), model.isDefault(), available);
                })
                .toList());
        // The caller's own OpenAI-compatible endpoints appear as models only for them.
        for (UserProviderKey key : userKeyService.customKeys(userId)) {
            overlaid.add(new ModelResponse(
                    ProviderResolver.CUSTOM_PREFIX + key.getProviderKey(),
                    key.getModelKey() + " (" + key.getProviderKey() + ")",
                    "custom",
                    "CUSTOM",
                    128_000,
                    4096,
                    List.of("chat", "streaming"),
                    true,
                    false,
                    false,
                    true));
        }
        return onlyAvailable ? overlaid.stream().filter(ModelResponse::available).toList() : overlaid;
    }

    /** Resolves a model key to its configuration, failing with a clear configuration error. */
    @Transactional(readOnly = true)
    public ModelConfiguration requireModel(String modelKey) {
        if (modelKey == null || modelKey.isBlank()) {
            throw new BadRequestException("A model must be selected.");
        }
        ModelConfiguration config = modelRepository.findByModelKey(modelKey)
                .orElseThrow(() -> new BadRequestException("Unknown model: " + modelKey));
        if (!config.isEnabled()) {
            throw new BadRequestException("Model " + modelKey + " is disabled.");
        }
        if (!providerRegistry.isConfigured(config.getProvider().getKey())) {
            throw new ProviderNotConfiguredException(
                    "The " + config.getProvider().getDisplayName() + " provider is not configured. Set its API key "
                            + "in the backend environment to use " + config.getDisplayName() + ".");
        }
        return config;
    }

    /** User-aware variant: the caller's own key counts as configured. */
    @Transactional(readOnly = true)
    public ModelConfiguration requireModel(String modelKey, java.util.UUID userId) {
        if (modelKey != null && modelKey.startsWith(ProviderResolver.CUSTOM_PREFIX)) {
            String slug = modelKey.substring(ProviderResolver.CUSTOM_PREFIX.length());
            UserKeyService.CustomCredential credential = userKeyService.resolveCustom(userId, slug)
                    .orElseThrow(() -> new BadRequestException("That custom model is not configured."));
            return ModelConfiguration.custom(modelKey, credential.modelKey(),
                    credential.modelKey() + " (" + slug + ")", modelKey, 4096);
        }
        ModelConfiguration config = requireModelConfig(modelKey);
        if (!providerResolver.isAvailable(userId, config.getProvider().getKey())) {
            throw new ProviderNotConfiguredException(
                    "The " + config.getProvider().getDisplayName() + " provider has no credentials. Add your own "
                            + "API key in Settings -> API keys, or ask the operator to configure it.");
        }
        return config;
    }

    private ModelConfiguration requireModelConfig(String modelKey) {
        if (modelKey == null || modelKey.isBlank()) {
            throw new BadRequestException("A model must be selected.");
        }
        ModelConfiguration config = modelRepository.findByModelKey(modelKey)
                .orElseThrow(() -> new BadRequestException("Unknown model: " + modelKey));
        if (!config.isEnabled()) {
            throw new BadRequestException("Model " + modelKey + " is disabled.");
        }
        return config;
    }

    @Transactional(readOnly = true)
    public String defaultModelKey() {
        List<ModelConfiguration> defaults = modelRepository.findByEnabledTrueAndDefaultModelTrue();
        return defaults.stream()
                .filter(config -> providerRegistry.isConfigured(config.getProvider().getKey()))
                .map(ModelConfiguration::getModelKey)
                .findFirst()
                .orElseGet(() -> modelRepository.findByEnabledTrueOrderByDisplayNameAsc().stream()
                        .filter(config -> providerRegistry.isConfigured(config.getProvider().getKey()))
                        .map(ModelConfiguration::getModelKey)
                        .findFirst()
                        .orElse(null));
    }
}
