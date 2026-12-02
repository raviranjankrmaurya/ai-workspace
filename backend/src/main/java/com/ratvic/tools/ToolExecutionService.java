package com.ratvic.tools;

import com.ratvic.tools.dto.ToolExecutionResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class ToolExecutionService {

    private final ToolExecutionRepository repository;

    public ToolExecutionService(ToolExecutionRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public ToolExecution start(UUID conversationId, String toolName, String inputSummary) {
        return start(conversationId, null, toolName, inputSummary);
    }

    @Transactional
    public ToolExecution start(UUID conversationId, UUID messageId, String toolName, String inputSummary) {
        ToolExecution execution = new ToolExecution(conversationId, messageId, toolName, inputSummary);
        return repository.save(execution);
    }

    @Transactional
    public void succeed(ToolExecution execution, String outputSummary, long latencyMs) {
        execution.succeed(outputSummary, latencyMs);
        repository.save(execution);
    }

    @Transactional
    public void fail(ToolExecution execution, String errorMessage, long latencyMs) {
        execution.fail(errorMessage, latencyMs);
        repository.save(execution);
    }

    @Transactional(readOnly = true)
    public List<ToolExecutionResponse> list(UUID conversationId) {
        return repository.findByConversationIdOrderByCreatedAtAsc(conversationId).stream()
                .map(ToolExecutionResponse::from)
                .toList();
    }
}
