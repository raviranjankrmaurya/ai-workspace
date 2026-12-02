package com.ratvic.tools;

import com.ratvic.common.exception.BadRequestException;
import com.ratvic.tools.dto.ToolDescriptor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
public class ToolRegistry {

    private final Map<String, Tool> tools = new LinkedHashMap<>();

    public ToolRegistry(List<Tool> registeredTools) {
        registeredTools.stream()
                .sorted(java.util.Comparator.comparing(Tool::category).thenComparing(Tool::name))
                .forEach(tool -> tools.put(tool.name(), tool));
    }

    public Tool require(String name) {
        Tool tool = tools.get(name == null ? "" : name.toLowerCase(Locale.ROOT));
        if (tool == null) {
            throw new BadRequestException("Unknown tool: " + name);
        }
        return tool;
    }

    public List<ToolDescriptor> catalog() {
        return tools.values().stream().map(ToolDescriptor::from).toList();
    }

    public List<Tool> all() {
        return List.copyOf(tools.values());
    }
}
