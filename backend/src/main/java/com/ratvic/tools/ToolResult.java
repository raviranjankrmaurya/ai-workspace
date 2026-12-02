package com.ratvic.tools;

public record ToolResult(boolean success, Object data, String summary, String error, long latencyMs) {

    public static ToolResult ok(Object data, String summary, long latencyMs) {
        return new ToolResult(true, data, summary, null, latencyMs);
    }

    public static ToolResult failed(String error, long latencyMs) {
        return new ToolResult(false, null, null, error, latencyMs);
    }
}
