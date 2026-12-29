package com.fraudgpt.backend.agent;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class AgentPlanValidatorTests {

    private final AgentPlanValidator validator = new AgentPlanValidator(
            new ObjectMapper(),
            new AgentToolRegistry(List.of()));

    @Test
    void acceptsBoundedPlanWithNoExecutableTool() {
        AgentPlan plan = validator.validate("""
                {"summary":"Prepare the task","steps":[
                  {"title":"Inspect requirements","description":"List the key constraints","toolName":null,"arguments":null}
                ]}
                """);

        assertEquals("Prepare the task", plan.summary());
        assertEquals(1, plan.steps().size());
        assertNull(plan.steps().getFirst().toolName());
        assertEquals(AgentPlanStepStatus.PENDING, plan.steps().getFirst().status());
    }

    @Test
    void rejectsUnknownFieldsAndUnavailableTools() {
        assertThrows(IllegalStateException.class, () -> validator.validate("""
                {"summary":"Plan","extra":"ignored","steps":[
                  {"title":"Inspect","description":"Review inputs","toolName":null,"arguments":null}
                ]}
                """));
        assertThrows(IllegalStateException.class, () -> validator.validate("""
                {"summary":"Plan","steps":[
                  {"title":"Read files","description":"Inspect local files","toolName":"filesystem.read","arguments":{}}
                ]}
                """));
    }

    @Test
    void rejectsPlansBeyondStepLimit() {
        String steps = java.util.stream.IntStream.range(0, 9)
                .mapToObj(index -> """
                        {"title":"Step %d","description":"Do one bounded planning action","toolName":null,"arguments":null}
                        """.formatted(index))
                .collect(java.util.stream.Collectors.joining(","));
        assertThrows(IllegalStateException.class,
                () -> validator.validate("{\"summary\":\"Plan\",\"steps\":[" + steps + "]}"));
    }

    @Test
    void onlyAcceptsRegisteredToolsGrantedToTheCurrentUser() {
        AgentToolDefinition definition = new AgentToolDefinition(
                "filesystem.read", "Read an approved file", AgentPermission.READ);
        AgentToolRegistry registry = new AgentToolRegistry(List.of(
                new TestTool(definition)));
        AgentPlanValidator registeredToolValidator =
                new AgentPlanValidator(new ObjectMapper(), registry);
        String plan = """
                {"summary":"Inspect a file","steps":[
                  {"title":"Read the file","description":"Review its contents","toolName":"filesystem.read","arguments":{"valid":true}}
                ]}
                """;

        assertThrows(IllegalStateException.class,
                () -> registeredToolValidator.validate(plan, Set.of()));
        assertEquals("filesystem.read", registeredToolValidator
                .validate(plan, Set.of("filesystem.read"))
                .steps().getFirst().toolName());
        assertThrows(IllegalStateException.class, () -> registeredToolValidator.validate("""
                {"summary":"Inspect a file","steps":[
                  {"title":"Read the file","description":"Review its contents","toolName":"filesystem.read","arguments":{"valid":false}}
                ]}
                """, Set.of("filesystem.read")));
    }

    private record TestTool(AgentToolDefinition definition) implements AgentTool {
        @Override
        public void validateArguments(Map<String, Object> arguments) {
            if (!Boolean.TRUE.equals(arguments.get("valid"))) {
                throw new IllegalArgumentException("Expected valid=true");
            }
        }

        @Override
        public Map<String, Object> execute(
                Map<String, Object> arguments,
                AgentToolContext context) {
            return Map.of();
        }
    }
}
