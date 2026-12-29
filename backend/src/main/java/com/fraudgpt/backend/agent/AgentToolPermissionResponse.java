package com.fraudgpt.backend.agent;

public record AgentToolPermissionResponse(
        String name,
        String description,
        AgentPermission permission,
        boolean enabled,
        boolean approvalRequired,
        int maxExecutionSeconds,
        int maxArgumentBytes
) {}
