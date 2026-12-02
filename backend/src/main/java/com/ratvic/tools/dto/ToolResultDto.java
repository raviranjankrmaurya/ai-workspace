package com.ratvic.tools.dto;

import com.ratvic.tools.ToolResult;

public record ToolResultDto(String tool, boolean success, String summary, Object data, String error,
                            long latencyMs) {

    public static ToolResultDto from(String tool, ToolResult result) {
        return new ToolResultDto(tool, result.success(), result.summary(), result.data(), result.error(),
                result.latencyMs());
    }
}
