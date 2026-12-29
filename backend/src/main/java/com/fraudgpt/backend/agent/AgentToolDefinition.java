package com.fraudgpt.backend.agent;

public record AgentToolDefinition(
        String name,
        String description,
        AgentPermission permission,
        int maxExecutionSeconds,
        int maxArgumentBytes,
        boolean approvalRequired
) {
    public AgentToolDefinition(String name, String description, AgentPermission permission) {
        this(name, description, permission, 10, 16 * 1024, false);
    }

    public AgentToolDefinition(
            String name,
            String description,
            AgentPermission permission,
            int maxExecutionSeconds,
            int maxArgumentBytes) {
        this(name, description, permission, maxExecutionSeconds, maxArgumentBytes, false);
    }

    public AgentToolDefinition {
        if (name == null || !name.matches("[a-z][a-z0-9._-]{0,99}")) {
            throw new IllegalArgumentException("Invalid agent tool name");
        }
        if (description == null || description.isBlank() || description.length() > 500) {
            throw new IllegalArgumentException("Invalid agent tool description");
        }
        if (permission == null) {
            throw new IllegalArgumentException("An agent tool permission is required");
        }
        if (maxExecutionSeconds < 1 || maxExecutionSeconds > 30) {
            throw new IllegalArgumentException(
                    "Agent tools must have a timeout between 1 and 30 seconds");
        }
        if (maxArgumentBytes < 1 || maxArgumentBytes > 16 * 1024) {
            throw new IllegalArgumentException(
                    "Agent tool arguments must be limited to 16 KiB or less");
        }
    }

    public boolean requiresApproval() {
        return permission == AgentPermission.DESTRUCTIVE
                || permission == AgentPermission.SENSITIVE
                || approvalRequired;
    }
}
