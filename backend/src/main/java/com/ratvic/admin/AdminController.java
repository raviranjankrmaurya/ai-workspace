package com.ratvic.admin;

import com.ratvic.artifacts.storage.StorageService;
import com.ratvic.cache.CacheService;
import com.ratvic.common.api.ApiResponse;
import com.ratvic.model.ModelCatalogService;
import com.ratvic.model.dto.ModelResponse;
import com.ratvic.model.dto.ProviderResponse;
import com.ratvic.search.provider.SearchProviderRegistry;
import com.ratvic.tools.ToolRegistry;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminController {

    private final ModelCatalogService modelCatalogService;
    private final SearchProviderRegistry searchProviderRegistry;
    private final CacheService cacheService;
    private final StorageService storageService;
    private final com.ratvic.auth.email.EmailSender emailSender;
    private final com.ratvic.config.EmailProperties emailProperties;
    private final ToolRegistry toolRegistry;

    public AdminController(ModelCatalogService modelCatalogService,
                           SearchProviderRegistry searchProviderRegistry,
                           CacheService cacheService,
                           StorageService storageService,
                           com.ratvic.auth.email.EmailSender emailSender,
                           com.ratvic.config.EmailProperties emailProperties,
                           ToolRegistry toolRegistry) {
        this.modelCatalogService = modelCatalogService;
        this.searchProviderRegistry = searchProviderRegistry;
        this.cacheService = cacheService;
        this.storageService = storageService;
        this.emailSender = emailSender;
        this.emailProperties = emailProperties;
        this.toolRegistry = toolRegistry;
    }

    /** Configuration health for operators: which providers have credentials, without exposing keys. */
    @GetMapping("/provider-health")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<Map<String, Object>> providerHealth() {
        List<ProviderResponse> providers = modelCatalogService.listProviders();
        List<ModelResponse> models = modelCatalogService.listModels(false);
        List<Map<String, Object>> searchProviders = searchProviderRegistry.all().stream()
                .map(provider -> Map.<String, Object>of(
                        "key", provider.key(),
                        "displayName", provider.displayName(),
                        "configured", provider.isConfigured()))
                .toList();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("aiProviders", providers);
        body.put("searchProviders", searchProviders);
        body.put("enabledModels", models.size());
        body.put("availableModels", models.stream().filter(ModelResponse::available).count());
        body.put("cache", Map.of("shared", cacheService.isShared(), "backend", cacheService.describe()));
        body.put("storage", storageService.describe());
        body.put("email", Map.of(
                "transport", emailSender.describe(),
                "configured", emailSender.isConfigured(),
                "from", emailProperties.fromOrDefault(),
                "testSender", emailProperties.fromOrDefault().toLowerCase().contains("resend.dev")));
        body.put("tools", toolRegistry.catalog().stream().map(t -> t.name()).toList());
        return ApiResponse.ok(body);
    }
}
