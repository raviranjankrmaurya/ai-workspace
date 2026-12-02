package com.ratvic.admin;

import com.ratvic.common.api.ApiResponse;
import com.ratvic.common.exception.BadRequestException;
import com.ratvic.common.exception.NotFoundException;
import com.ratvic.model.ModelCatalogService;
import com.ratvic.model.ModelConfiguration;
import com.ratvic.model.ModelConfigurationRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Lets an operator retarget or retire a model when a provider renames or removes an id, without
 * waiting for a release. The catalog key stays stable, so old conversations keep working.
 */
@RestController
@RequestMapping("/api/v1/admin/models")
@PreAuthorize("hasRole('ADMIN')")
public class ModelAdminController {

    public record ModelAdminResponse(String modelKey, String upstreamModelKey, String displayName,
                                     String provider, boolean enabled, int maxOutputTokens) {
        static ModelAdminResponse from(ModelConfiguration config) {
            return new ModelAdminResponse(config.getModelKey(), config.apiModelId(), config.getDisplayName(),
                    config.getProvider().getKey(), config.isEnabled(), config.getMaxOutputTokens());
        }
    }

    public record UpdateModelRequest(
            @Size(max = 160) String upstreamModelKey,
            @Size(max = 160) String displayName,
            Boolean enabled,
            @Min(256) @Max(32768) Integer maxOutputTokens) {
    }

    private final ModelConfigurationRepository repository;
    private final ModelCatalogService catalogService;

    public ModelAdminController(ModelConfigurationRepository repository, ModelCatalogService catalogService) {
        this.repository = repository;
        this.catalogService = catalogService;
    }

    @GetMapping
    public ApiResponse<List<ModelAdminResponse>> list() {
        return ApiResponse.ok(repository.findAll().stream().map(ModelAdminResponse::from).toList());
    }

    @PatchMapping("/{modelKey}")
    @Transactional
    public ApiResponse<ModelAdminResponse> update(@PathVariable String modelKey,
                                                  @Valid @RequestBody UpdateModelRequest request) {
        ModelConfiguration config = repository.findByModelKey(modelKey)
                .orElseThrow(() -> new NotFoundException("Unknown model: " + modelKey));
        if (request.upstreamModelKey() != null) {
            String id = request.upstreamModelKey().trim();
            if (id.isEmpty()) {
                throw new BadRequestException("upstreamModelKey cannot be empty.");
            }
            config.setUpstreamModelKey(id);
        }
        if (request.displayName() != null) {
            config.setDisplayName(request.displayName().trim());
        }
        if (request.enabled() != null) {
            config.setEnabled(request.enabled());
        }
        if (request.maxOutputTokens() != null) {
            config.setMaxOutputTokens(request.maxOutputTokens());
        }
        repository.save(config);
        catalogService.refresh();
        return ApiResponse.ok(ModelAdminResponse.from(config));
    }
}
