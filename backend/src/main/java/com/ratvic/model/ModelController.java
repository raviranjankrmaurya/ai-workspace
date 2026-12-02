package com.ratvic.model;

import com.ratvic.common.api.ApiResponse;
import com.ratvic.model.dto.ModelResponse;
import com.ratvic.model.dto.ProviderResponse;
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

    @GetMapping
    public ApiResponse<List<ModelResponse>> models(
            @RequestParam(name = "availableOnly", defaultValue = "false") boolean availableOnly) {
        return ApiResponse.ok(modelCatalogService.listModels(availableOnly));
    }

    @GetMapping("/available")
    public ApiResponse<List<ModelResponse>> available() {
        return ApiResponse.ok(modelCatalogService.listModels(true));
    }

    @GetMapping("/providers")
    public ApiResponse<List<ProviderResponse>> providers() {
        return ApiResponse.ok(modelCatalogService.listProviders());
    }

    /** Evicts the cached catalog so a newly added API key or model row appears immediately. */
    @PostMapping("/refresh")
    public ApiResponse<List<ModelResponse>> refresh() {
        modelCatalogService.refresh();
        return ApiResponse.ok(modelCatalogService.listModels(false));
    }
}
