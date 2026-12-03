package com.ratvic.projects;

import com.ratvic.common.api.ApiResponse;
import com.ratvic.security.UserPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/projects")
public class ProjectController {

    public record CreateProjectRequest(
            @NotBlank(message = "A project name is required") @Size(max = 120) String name,
            @Size(max = 2000) String description) {
    }

    public record AddDocumentRequest(@jakarta.validation.constraints.NotNull UUID fileId) {
    }

    private final ProjectService projectService;

    public ProjectController(ProjectService projectService) {
        this.projectService = projectService;
    }

    @GetMapping
    public ApiResponse<List<ProjectService.ProjectResponse>> list(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(projectService.list(principal.id()));
    }

    @PostMapping
    public ApiResponse<ProjectService.ProjectResponse> create(@AuthenticationPrincipal UserPrincipal principal,
                                                              @Valid @RequestBody CreateProjectRequest request) {
        return ApiResponse.ok(projectService.create(principal.id(), request.name(), request.description()));
    }

    @GetMapping("/{id}")
    public ApiResponse<ProjectService.ProjectDetail> detail(@AuthenticationPrincipal UserPrincipal principal,
                                                            @PathVariable UUID id) {
        return ApiResponse.ok(projectService.detail(principal.id(), id));
    }

    @PostMapping("/{id}/documents")
    public ApiResponse<ProjectService.ProjectDetail> addDocument(@AuthenticationPrincipal UserPrincipal principal,
                                                                 @PathVariable UUID id,
                                                                 @Valid @RequestBody AddDocumentRequest request) {
        return ApiResponse.ok(projectService.addDocument(principal.id(), id, request.fileId()));
    }

    @DeleteMapping("/{id}/documents/{fileId}")
    public ApiResponse<Void> removeDocument(@AuthenticationPrincipal UserPrincipal principal,
                                            @PathVariable UUID id, @PathVariable UUID fileId) {
        projectService.removeDocument(principal.id(), id, fileId);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID id) {
        projectService.delete(principal.id(), id);
        return ApiResponse.ok(null);
    }
}
