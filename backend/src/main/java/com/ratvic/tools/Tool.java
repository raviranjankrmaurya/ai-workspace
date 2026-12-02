package com.ratvic.tools;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * One capability, one file. Tools are registered by name and executed through
 * {@link ToolRunner}, which records an audit row for every call.
 */
public interface Tool {

    String name();

    String displayName();

    String description();

    ToolCategory category();

    /** JSON Schema for the tool arguments, used by the UI, the CLI and future function calling. */
    JsonNode inputSchema();

    ToolResult execute(ToolContext context, JsonNode input);
}
