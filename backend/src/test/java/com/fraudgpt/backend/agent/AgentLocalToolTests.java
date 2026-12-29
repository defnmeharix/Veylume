package com.fraudgpt.backend.agent;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AgentLocalToolTests {

    @Test
    void filesystemToolAllowsOnlyWorkspaceActionsAndSafeFileNames() {
        AgentWorkspaceTool tool = new AgentWorkspaceTool();
        assertDoesNotThrow(() -> tool.validateArguments(Map.of("action", "list")));
        assertDoesNotThrow(() -> tool.validateArguments(Map.of(
                "action", "create", "fileName", "notes.txt", "content", "hello")));
        assertThrows(IllegalArgumentException.class, () -> tool.validateArguments(Map.of(
                "action", "read", "fileName", "../secrets.txt")));
        assertThrows(IllegalArgumentException.class, () -> tool.validateArguments(Map.of(
                "action", "create", "fileName", "notes.txt", "content", "hello", "overwrite", true)));
        assertThrows(IllegalArgumentException.class, () -> tool.validateArguments(Map.of(
                "action", "create",
                "fileName", "large.txt",
                "content", "x".repeat(8 * 1024 + 1))));
    }

    @Test
    void terminalAcceptsOnlyFixedCommands() {
        AgentTerminalTool tool = new AgentTerminalTool(
                new AgentSandboxRunner("docker", "fraudgpt-agent-sandbox:1"));
        assertDoesNotThrow(() -> tool.validateArguments(Map.of("command", "list_files")));
        assertDoesNotThrow(() -> tool.validateArguments(Map.of("command", "git_status")));
        assertThrows(IllegalArgumentException.class, () -> tool.validateArguments(Map.of(
                "command", "git", "arguments", "push origin main")));
    }

    @Test
    void sandboxCommandsAreFixedAndContainerHasRestrictiveRuntimeOptions() {
        AgentSandboxRunner runner =
                new AgentSandboxRunner("docker", "fraudgpt-agent-sandbox:1");
        List<String> arguments = runner.commandArguments(
                Path.of("/Users/test/Documents/FraudGPT"), "git_status");

        assertTrue(arguments.contains("--network=none"));
        assertTrue(arguments.contains("--read-only"));
        assertTrue(arguments.contains("--cap-drop=ALL"));
        assertTrue(arguments.contains("--security-opt=no-new-privileges:true"));
        assertTrue(arguments.contains("--memory=128m"));
        assertTrue(arguments.contains("--pids-limit=32"));
        assertTrue(arguments.contains("--mount=type=bind,source=/Users/test/Documents/FraudGPT,target=/workspace,readonly"));
        assertTrue(arguments.contains("--entrypoint=/usr/bin/git"));
        assertTrue(arguments.contains("status"));
        assertFalse(arguments.stream().anyMatch(argument -> argument.contains("sh -c")));
        assertThrows(IllegalArgumentException.class, () -> runner.commandArguments(
                Path.of("/tmp/workspace"), "arbitrary"));
    }

    @Test
    void desktopAndBrowserActionsUseFixedAllowLists() {
        AgentDesktopTool desktopTool = new AgentDesktopTool();
        assertDoesNotThrow(() -> desktopTool.validateArguments(
                Map.of("application", "Calculator")));
        assertDoesNotThrow(() -> desktopTool.validateArguments(
                Map.of("application", "Ableton Live 12 Suite")));
        assertThrows(IllegalArgumentException.class, () -> desktopTool.validateArguments(
                Map.of("application", "/Applications/Anything.app")));

        AgentBrowserTool browserTool = new AgentBrowserTool();
        assertDoesNotThrow(() -> browserTool.validateArguments(
                Map.of("url", "https://example.com/docs")));
        assertThrows(IllegalArgumentException.class, () -> browserTool.validateArguments(
                Map.of("url", "http://localhost:8080/admin")));
        assertThrows(IllegalArgumentException.class, () -> browserTool.validateArguments(
                Map.of("url", "https://127.1/")));
        assertThrows(IllegalArgumentException.class, () -> browserTool.validateArguments(
                Map.of("url", "https://0x7f000001/")));
        assertThrows(IllegalArgumentException.class, () -> browserTool.validateArguments(
                Map.of("url", "https://user:password@example.com/")));
        assertThrows(IllegalArgumentException.class, () -> browserTool.validateArguments(
                Map.of("url", "file:///Users/me/secret.txt")));
    }
}
