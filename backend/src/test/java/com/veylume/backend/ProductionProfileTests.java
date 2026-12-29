package com.veylume.backend;

import com.veylume.backend.agent.AgentToolDefinition;
import com.veylume.backend.agent.AgentToolRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertFalse;

@SpringBootTest(properties = {
        "DATABASE_URL=jdbc:postgresql://localhost:5432/veylume",
        "DB_USERNAME=veylume_app",
        "VEYLUME_CORS_ALLOWED_ORIGINS=https://veylume.example.com"
})
@ActiveProfiles("prod")
class ProductionProfileTests {

    private static final Set<String> LOCAL_HOST_TOOLS = Set.of(
            "filesystem.workspace",
            "terminal.run_allowlisted",
            "desktop.open_app",
            "browser.open_url",
            "ableton.compose_midi");

    @Autowired
    private AgentToolRegistry agentToolRegistry;

    @Test
    void productionProfileDisablesLocalAgentTools() {
        Set<String> registered = agentToolRegistry.definitions().stream()
                .map(AgentToolDefinition::name)
                .collect(Collectors.toSet());
        for (String localTool : LOCAL_HOST_TOOLS) {
            assertFalse(registered.contains(localTool),
                    "Local host tool must be disabled in prod: " + localTool);
        }
    }
}
