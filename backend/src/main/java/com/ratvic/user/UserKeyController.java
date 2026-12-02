package com.ratvic.user;

import com.ratvic.common.api.ApiResponse;
import com.ratvic.security.UserPrincipal;
import com.ratvic.user.dto.SaveUserKeyRequest;
import com.ratvic.user.dto.UserKeyResponse;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Manage the caller's own provider keys (BYOK). */
@RestController
@RequestMapping("/api/v1/users/me/keys")
public class UserKeyController {

    private final UserKeyService userKeyService;

    public UserKeyController(UserKeyService userKeyService) {
        this.userKeyService = userKeyService;
    }

    @GetMapping
    public ApiResponse<List<UserKeyResponse>> list(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(userKeyService.list(principal.id()));
    }

    @PutMapping("/{provider}")
    public ApiResponse<UserKeyResponse> save(@AuthenticationPrincipal UserPrincipal principal,
                                             @PathVariable String provider,
                                             @Valid @RequestBody SaveUserKeyRequest request) {
        return ApiResponse.ok(userKeyService.save(principal.id(), provider, request.apiKey(),
                request.baseUrl(), request.model()));
    }

    @DeleteMapping("/{provider}")
    public ApiResponse<Void> delete(@AuthenticationPrincipal UserPrincipal principal,
                                    @PathVariable String provider) {
        userKeyService.delete(principal.id(), provider);
        return ApiResponse.ok(null);
    }
}
