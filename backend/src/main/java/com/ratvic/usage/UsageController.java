package com.ratvic.usage;

import com.ratvic.common.api.ApiResponse;
import com.ratvic.security.UserPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/usage")
public class UsageController {

    private final UsageService usageService;

    public UsageController(UsageService usageService) {
        this.usageService = usageService;
    }

    @GetMapping("/summary")
    public ApiResponse<UsageService.UsageSummary> summary(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(usageService.summary(principal.id()));
    }
}
