package com.ratvic.tools;

import com.fasterxml.jackson.databind.JsonNode;
import com.ratvic.common.api.ApiResponse;
import com.ratvic.security.UserPrincipal;
import com.ratvic.tools.dto.ToolDescriptor;
import com.ratvic.tools.dto.ToolResultDto;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/tools")
public class ToolController {

    private final ToolRunner toolRunner;

    public ToolController(ToolRunner toolRunner) {
        this.toolRunner = toolRunner;
    }

    @GetMapping
    public ApiResponse<List<ToolDescriptor>> catalog() {
        return ApiResponse.ok(toolRunner.catalog());
    }

    @PostMapping("/{name}")
    public ApiResponse<ToolResultDto> execute(@AuthenticationPrincipal UserPrincipal principal,
                                              @PathVariable String name,
                                              @RequestBody(required = false) JsonNode input) {
        return ApiResponse.ok(toolRunner.execute(name, ToolContext.of(principal.id()), input));
    }
}
