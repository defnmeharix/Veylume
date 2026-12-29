package com.fraudgpt.backend.agent;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AgentToolRegistryTests {

    @Test
    void registryListsToolsInStableNameOrder() {
        AgentToolRegistry registry = new AgentToolRegistry(List.of(
                new TestTool(new AgentToolDefinition(
                        "system.info", "Read basic system information", AgentPermission.READ)),
                new TestTool(new AgentToolDefinition(
                        "filesystem.read", "Read an approved file", AgentPermission.READ))));

        assertEquals(
                List.of("filesystem.read", "system.info"),
                registry.definitions().stream().map(AgentToolDefinition::name).toList());
    }

    @Test
    void registryRejectsDuplicateNamesAndUnboundedLimits() {
        AgentToolDefinition definition = new AgentToolDefinition(
                "filesystem.read", "Read an approved file", AgentPermission.READ);
        assertThrows(IllegalArgumentException.class, () -> new AgentToolRegistry(List.of(
                new TestTool(definition),
                new TestTool(definition))));
        assertThrows(IllegalArgumentException.class, () -> new AgentToolDefinition(
                "terminal.execute", "Run an approved command", AgentPermission.SENSITIVE, 31, 1024));
        assertThrows(IllegalArgumentException.class, () -> new AgentToolDefinition(
                "terminal.execute", "Run an approved command", AgentPermission.SENSITIVE, 10, 17 * 1024));
    }

    @Test
    void allRegisteredLocalToolsHaveValidDefinitions() {
        AgentToolRegistry registry = new AgentToolRegistry(List.of(
                new AbletonComposeMidiTool(),
                new AgentWorkspaceTool(),
                new AgentTerminalTool(new AgentSandboxRunner(
                        "docker", "fraudgpt-agent-sandbox:1")),
                new AgentDesktopTool(),
                new AgentBrowserTool()));

        assertEquals(5, registry.definitions().size());
        assertTrue(registry.definitions().stream()
                .allMatch(definition -> definition.maxArgumentBytes() <= 16 * 1024));
    }

    private record TestTool(AgentToolDefinition definition) implements AgentTool {
        @Override
        public Map<String, Object> execute(
                Map<String, Object> arguments,
                AgentToolContext context) {
            return Map.of();
        }
    }
}
