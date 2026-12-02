package com.ratvic.model;

import com.ratvic.common.api.ApiResponse;
import com.ratvic.model.dto.ModelResponse;
import com.ratvic.model.dto.ProviderResponse;
import com.ratvic.security.UserPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/models")
public class ModelController {

    private final ModelCatalogService modelCatalogService;

    public ModelController(ModelCatalogService modelCatalogService) {
        this.modelCatalogService = modelCatalogService;
    }

    /** Availability is per caller: a model counts as available when the server or the user has a key. */
    @GetMapping
    public ApiResponse<List<ModelResponse>> models(@AuthenticationPrincipal UserPrincipal principal,
                                                   @RequestParam(name = "availableOnly", defaultValue = "false")
                                                   boolean availableOnly) {
        return ApiResponse.ok(modelCatalogService.listModels(availableOnly, principal.id()));
    }

    @GetMapping("/available")
    public ApiResponse<List<ModelResponse>> available(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(modelCatalogService.listModels(true, principal.id()));
    }

    @GetMapping("/providers")
    public ApiResponse<List<ProviderResponse>> providers() {
        return ApiResponse.ok(modelCatalogService.listProviders());
    }

    /** Evicts the cached catalog so a newly added API key or model row appears immediately. */
    @PostMapping("/refresh")
    public ApiResponse<List<ModelResponse>> refresh(@AuthenticationPrincipal UserPrincipal principal) {
        modelCatalogService.refresh();
        return ApiResponse.ok(modelCatalogService.listModels(false, principal.id()));
    }
}
