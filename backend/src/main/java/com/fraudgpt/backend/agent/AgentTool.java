package com.fraudgpt.backend.agent;

import java.util.Map;

public interface AgentTool {
    AgentToolDefinition definition();

    default void validateArguments(Map<String, Object> arguments) {
        if (arguments == null) {
            throw new IllegalArgumentException("Tool arguments are required");
        }
    }

    Map<String, Object> execute(
            Map<String, Object> arguments,
            AgentToolContext context) throws Exception;
}
