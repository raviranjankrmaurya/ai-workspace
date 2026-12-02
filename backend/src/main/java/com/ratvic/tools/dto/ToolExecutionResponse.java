package com.ratvic.tools.dto;

import com.ratvic.tools.ToolExecution;

import java.time.Instant;
import java.util.UUID;

public record ToolExecutionResponse(
        UUID id,
        String toolName,
        String status,
        String inputSummary,
        String outputSummary,
        Long latencyMs,
        String errorMessage,
        Instant createdAt) {

    public static ToolExecutionResponse from(ToolExecution execution) {
        return new ToolExecutionResponse(
                execution.getId(),
                execution.getToolName(),
                execution.getStatus().name(),
                execution.getInputSummary(),
                execution.getOutputSummary(),
                execution.getLatencyMs(),
                execution.getErrorMessage(),
                execution.getCreatedAt());
    }
}
