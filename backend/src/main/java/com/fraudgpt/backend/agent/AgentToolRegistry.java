package com.fraudgpt.backend.agent;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

@Component
public class AgentToolRegistry {
    private final Map<String, AgentTool> tools;

    public AgentToolRegistry(List<AgentTool> tools) {
        Map<String, AgentTool> registered = new LinkedHashMap<>();
        for (AgentTool tool : tools) {
            if (tool == null || tool.definition() == null) {
                throw new IllegalArgumentException("Registered agent tools require a definition");
            }
            String name = tool.definition().name();
            if (registered.putIfAbsent(name, tool) != null) {
                throw new IllegalArgumentException("Duplicate agent tool name: " + name);
            }
        }
        this.tools = Map.copyOf(registered);
    }

    public List<AgentToolDefinition> definitions() {
        return tools.values().stream()
                .map(AgentTool::definition)
                .sorted((left, right) -> left.name().compareTo(right.name()))
                .toList();
    }

    public Optional<AgentTool> find(String name) {
        return name == null ? Optional.empty() : Optional.ofNullable(tools.get(name));
    }
}
