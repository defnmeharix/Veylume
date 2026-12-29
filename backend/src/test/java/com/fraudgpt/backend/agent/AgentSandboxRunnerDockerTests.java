package com.fraudgpt.backend.agent;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Comparator;

import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledIfSystemProperty(named = "fraudgpt.docker.integration", matches = "true")
class AgentSandboxRunnerDockerTests {

    @Test
    void runsAllowlistedListingInsideTheLocalContainer() throws Exception {
        Path workspace = Files.createTempDirectory(
                Path.of("target"), "agent-sandbox-test-").toAbsolutePath();
        try {
            Files.writeString(workspace.resolve("sandbox-check.txt"), "read-only mount");
            AgentSandboxRunner runner =
                    new AgentSandboxRunner("docker", "fraudgpt-agent-sandbox:1");
            AgentToolContext context = new AgentToolContext(
                    Instant.now().plusSeconds(15), () -> false);

            String output = runner.run(workspace, "list_files", context);

            assertTrue(output.contains("sandbox-check.txt"));
        } finally {
            try (var paths = Files.walk(workspace)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                    Files.deleteIfExists(path);
                }
            }
        }
    }
}
