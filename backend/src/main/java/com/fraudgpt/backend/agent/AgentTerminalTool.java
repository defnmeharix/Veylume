package com.fraudgpt.backend.agent;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.Map;

@Component
@ConditionalOnProperty(
        prefix = "fraudgpt.agent.local-tools",
        name = "enabled",
        havingValue = "true",
        matchIfMissing = true)
public class AgentTerminalTool implements AgentTool {

    private static final String DESCRIPTION = """
            Run only a fixed safe command inside the Docker sandbox with the
            read-only ~/Documents/FraudGPT workspace mounted. Arguments:
            {"command":"list_files"} or {"command":"git_status"}. Arbitrary shell,
            scripts, command arguments, and network operations are not supported.
            Docker and the local FraudGPT sandbox image are required.
            """;

    private final AgentSandboxRunner sandboxRunner;

    public AgentTerminalTool(AgentSandboxRunner sandboxRunner) {
        this.sandboxRunner = sandboxRunner;
    }

    @Override
    public AgentToolDefinition definition() {
        return new AgentToolDefinition(
                "terminal.run_allowlisted",
                DESCRIPTION,
                AgentPermission.SENSITIVE,
                15,
                128,
                true);
    }

    @Override
    public void validateArguments(Map<String, Object> arguments) {
        AgentTool.super.validateArguments(arguments);
        if (arguments.size() != 1
                || !("list_files".equals(arguments.get("command"))
                || "git_status".equals(arguments.get("command")))) {
            throw new IllegalArgumentException(
                    "Command must be list_files or git_status");
        }
    }

    @Override
    public Map<String, Object> execute(
            Map<String, Object> arguments,
            AgentToolContext context) throws Exception {
        validateArguments(arguments);
        context.checkCancelled();
        Path workspace = AgentWorkspace.root();
        String command = (String) arguments.get("command");
        String output = sandboxRunner.run(workspace, command, context);
        return Map.of("command", command, "workspace", workspace.toString(), "output", output);
    }
}
