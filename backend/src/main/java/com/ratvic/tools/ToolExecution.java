package com.ratvic.tools;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "tool_executions")
public class ToolExecution {

    @Id
    private UUID id;

    @Column(name = "conversation_id")
    private UUID conversationId;

    @Column(name = "message_id")
    private UUID messageId;

    @Column(name = "tool_name", nullable = false, length = 80)
    private String toolName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ToolExecutionStatus status;

    @Column(name = "input_summary", length = 500)
    private String inputSummary;

    @Column(name = "output_summary", length = 500)
    private String outputSummary;

    @Column(name = "latency_ms")
    private Long latencyMs;

    @Column(name = "error_message", length = 500)
    private String errorMessage;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected ToolExecution() {
    }

    public ToolExecution(UUID conversationId, UUID messageId, String toolName, String inputSummary) {
        this.id = UUID.randomUUID();
        this.conversationId = conversationId;
        this.messageId = messageId;
        this.toolName = toolName;
        this.inputSummary = inputSummary;
        this.status = ToolExecutionStatus.RUNNING;
    }

    @PrePersist
    void onCreate() {
        if (id == null) {
            id = UUID.randomUUID();
        }
        createdAt = Instant.now();
    }

    public void succeed(String outputSummary, long latencyMs) {
        this.status = ToolExecutionStatus.SUCCESS;
        this.outputSummary = truncate(outputSummary);
        this.latencyMs = latencyMs;
    }

    public void fail(String errorMessage, long latencyMs) {
        this.status = ToolExecutionStatus.FAILED;
        this.errorMessage = truncate(errorMessage);
        this.latencyMs = latencyMs;
    }

    private static String truncate(String value) {
        if (value == null) {
            return null;
        }
        return value.length() <= 500 ? value : value.substring(0, 500);
    }

    public UUID getConversationId() {
        return conversationId;
    }

    public UUID getMessageId() {
        return messageId;
    }

    public UUID getId() {
        return id;
    }

    public String getToolName() {
        return toolName;
    }

    public ToolExecutionStatus getStatus() {
        return status;
    }

    public String getInputSummary() {
        return inputSummary;
    }

    public String getOutputSummary() {
        return outputSummary;
    }

    public Long getLatencyMs() {
        return latencyMs;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
