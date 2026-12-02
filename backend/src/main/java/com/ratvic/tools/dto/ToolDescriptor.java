package com.ratvic.tools.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.ratvic.tools.Tool;

public record ToolDescriptor(String name, String displayName, String description, String category,
                             JsonNode inputSchema) {

    public static ToolDescriptor from(Tool tool) {
        return new ToolDescriptor(tool.name(), tool.displayName(), tool.description(),
                tool.category().name(), tool.inputSchema());
    }
}
