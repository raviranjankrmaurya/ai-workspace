package com.ratvic.user;

import com.ratvic.common.api.ApiResponse;
import com.ratvic.security.UserPrincipal;
import com.ratvic.user.dto.UpdateProfileRequest;
import com.ratvic.user.dto.UserResponse;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    public ApiResponse<UserResponse> me(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(userService.getProfile(principal.id()));
    }

    @PatchMapping("/me")
    public ApiResponse<UserResponse> update(@AuthenticationPrincipal UserPrincipal principal,
                                            @Valid @RequestBody UpdateProfileRequest request) {
        return ApiResponse.ok(userService.updateProfile(principal.id(), request));
    }

    @GetMapping("/me/preferences")
    public ApiResponse<Map<String, String>> preferences(@AuthenticationPrincipal UserPrincipal principal) {
        UserResponse user = userService.getProfile(principal.id());
        return ApiResponse.ok(Map.of(
                "theme", user.theme() == null ? "system" : user.theme(),
                "defaultModelKey", user.defaultModelKey() == null ? "" : user.defaultModelKey()));
    }

    @PutMapping("/me/preferences")
    public ApiResponse<UserResponse> updatePreferences(@AuthenticationPrincipal UserPrincipal principal,
                                                       @Valid @RequestBody UpdateProfileRequest request) {
        return ApiResponse.ok(userService.updateProfile(principal.id(), request));
    }
}
