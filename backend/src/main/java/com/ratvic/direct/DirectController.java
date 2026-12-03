package com.ratvic.direct;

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
@RequestMapping("/api/v1/direct")
public class DirectController {

    public record OpenThreadRequest(@NotBlank(message = "A username is required") String username) {
    }

    public record SendMessageRequest(
            @Size(max = 8000, message = "Message is too long") String content,
            UUID fileId) {
    }

    private final DirectService directService;

    public DirectController(DirectService directService) {
        this.directService = directService;
    }

    @GetMapping("/threads")
    public ApiResponse<List<DirectService.ThreadResponse>> threads(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(directService.threads(principal.id()));
    }

    @PostMapping("/threads")
    public ApiResponse<DirectService.ThreadResponse> open(@AuthenticationPrincipal UserPrincipal principal,
                                                          @Valid @RequestBody OpenThreadRequest request) {
        return ApiResponse.ok(directService.open(principal.id(), request.username()));
    }

    @GetMapping("/threads/{id}/messages")
    public ApiResponse<List<DirectService.MessageResponse>> messages(@AuthenticationPrincipal UserPrincipal principal,
                                                                     @PathVariable UUID id) {
        return ApiResponse.ok(directService.messages(principal.id(), id));
    }

    @PostMapping("/threads/{id}/messages")
    public ApiResponse<List<DirectService.MessageResponse>> send(@AuthenticationPrincipal UserPrincipal principal,
                                                                 @PathVariable UUID id,
                                                                 @Valid @RequestBody SendMessageRequest request) {
        return ApiResponse.ok(directService.send(principal.id(), id, request.content(), request.fileId()));
    }
}
