package com.ratvic.search;

import com.ratvic.common.api.ApiResponse;
import com.ratvic.security.UserPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/discover")
public class DiscoverController {

    private final DiscoverService discoverService;

    public DiscoverController(DiscoverService discoverService) {
        this.discoverService = discoverService;
    }

    @GetMapping
    public ApiResponse<DiscoverService.DiscoverFeed> feed(@AuthenticationPrincipal UserPrincipal principal,
                                                          @RequestParam(name = "topic", defaultValue = "top") String topic,
                                                          @RequestParam(name = "limit", defaultValue = "12") int limit) {
        return ApiResponse.ok(discoverService.feed(principal.id(), topic, limit));
    }

    @GetMapping("/topics")
    public ApiResponse<List<String>> topics() {
        return ApiResponse.ok(discoverService.topics());
    }
}
