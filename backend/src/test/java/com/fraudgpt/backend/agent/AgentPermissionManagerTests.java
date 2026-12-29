package com.fraudgpt.backend.agent;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AgentPermissionManagerTests {

    @Test
    void readAndWriteToolsRequireAnEnabledMatchingGrant() {
        AgentToolDefinition read = new AgentToolDefinition(
                "filesystem.read", "Read a selected file", AgentPermission.READ);
        AgentToolDefinition write = new AgentToolDefinition(
                "filesystem.write", "Write a selected file", AgentPermission.WRITE);

        assertEquals(AgentPermissionDecision.ALLOWED,
                AgentPermissionManager.decide(read, AgentPermission.READ, true, false));
        assertEquals(AgentPermissionDecision.DENIED,
                AgentPermissionManager.decide(write, AgentPermission.READ, true, true));
        assertEquals(AgentPermissionDecision.DENIED,
                AgentPermissionManager.decide(read, AgentPermission.READ, false, true));
    }

    @Test
    void destructiveAndSensitiveToolsNeedPerOperationApproval() {
        AgentToolDefinition destructive = new AgentToolDefinition(
                "filesystem.delete", "Delete a selected file", AgentPermission.DESTRUCTIVE);
        AgentToolDefinition sensitive = new AgentToolDefinition(
                "terminal.execute", "Run an approved command", AgentPermission.SENSITIVE);

        assertEquals(AgentPermissionDecision.APPROVAL_REQUIRED,
                AgentPermissionManager.decide(
                        destructive, AgentPermission.DESTRUCTIVE, true, false));
        assertEquals(AgentPermissionDecision.ALLOWED,
                AgentPermissionManager.decide(
                        destructive, AgentPermission.DESTRUCTIVE, true, true));
        assertEquals(AgentPermissionDecision.APPROVAL_REQUIRED,
                AgentPermissionManager.decide(
                        sensitive, AgentPermission.SENSITIVE, true, false));
    }
}
