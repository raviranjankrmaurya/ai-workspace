package com.ratvic.tools;

import com.fasterxml.jackson.databind.JsonNode;
import com.ratvic.common.exception.ApiException;
import com.ratvic.tools.dto.ToolResultDto;
import com.ratvic.tools.dto.ToolDescriptor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class ToolRunner {

    private static final Logger log = LoggerFactory.getLogger(ToolRunner.class);

    private final ToolRegistry registry;
    private final ToolExecutionService toolExecutionService;

    public ToolRunner(ToolRegistry registry, ToolExecutionService toolExecutionService) {
        this.registry = registry;
        this.toolExecutionService = toolExecutionService;
    }

    public List<ToolDescriptor> catalog() {
        return registry.catalog();
    }

    /**
     * Executes a tool and always records an audit row. Provider failures become a failed
     * {@link ToolResult} with a readable message; programming errors propagate.
     */
    public ToolResultDto execute(String toolName, ToolContext context, JsonNode input) {
        Tool tool = registry.require(toolName);
        long startedAt = System.currentTimeMillis();
        ToolExecution execution = toolExecutionService.start(
                context.conversationId(), context.messageId(), tool.name(), summarizeInput(input));
        ToolResult result;
        try {
            result = tool.execute(context, input == null ? com.fasterxml.jackson.databind.node.JsonNodeFactory
                    .instance.objectNode() : input);
        } catch (ApiException ex) {
            result = ToolResult.failed(ex.getMessage(), System.currentTimeMillis() - startedAt);
        } catch (RuntimeException ex) {
            log.warn("Tool {} failed: {}", tool.name(), ex.getMessage());
            result = ToolResult.failed("The tool failed unexpectedly.", System.currentTimeMillis() - startedAt);
        }
        if (result.success()) {
            toolExecutionService.succeed(execution, result.summary(), result.latencyMs());
        } else {
            toolExecutionService.fail(execution, result.error(), result.latencyMs());
        }
        return ToolResultDto.from(tool.name(), result);
    }

    private String summarizeInput(JsonNode input) {
        if (input == null) {
            return null;
        }
        String raw = input.toString();
        return raw.length() <= 480 ? raw : raw.substring(0, 480);
    }

    public Tool require(String name) {
        return registry.require(name);
    }

    public static UUID conversationIdOrNull(ToolContext context) {
        return context == null ? null : context.conversationId();
    }
}
