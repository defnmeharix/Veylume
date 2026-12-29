package com.fraudgpt.backend.agent;

import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Component
public class AgentPlanValidator {

    private static final int MAX_STEPS = 8;

    private final ObjectMapper objectMapper;
    private final AgentToolRegistry toolRegistry;

    public AgentPlanValidator(ObjectMapper objectMapper, AgentToolRegistry toolRegistry) {
        this.objectMapper = objectMapper;
        this.toolRegistry = toolRegistry;
    }

    public AgentPlan validate(String rawPlan) {
        Set<String> registeredTools = toolRegistry.definitions().stream()
                .map(AgentToolDefinition::name)
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
        return validate(rawPlan, registeredTools);
    }

    public AgentPlan validate(String rawPlan, Set<String> permittedToolNames) {
        final JsonNode root;
        final AgentPlan decoded;
        try {
            root = objectMapper.readTree(rawPlan);
            decoded = objectMapper.readValue(rawPlan, AgentPlan.class);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Ollama returned an invalid plan document", exception);
        }
        if (root == null || !root.isObject() || root.size() != 2
                || !root.path("summary").isTextual()
                || !root.path("steps").isArray()) {
            throw new IllegalStateException("Ollama returned an invalid plan shape");
        }

        String summary = root.path("summary").stringValue();
        JsonNode stepNodes = root.path("steps");
        if (summary.isBlank() || summary.length() > 500
                || stepNodes.isEmpty() || stepNodes.size() > MAX_STEPS
                || decoded == null || decoded.steps() == null
                || decoded.steps().size() != stepNodes.size()) {
            throw new IllegalStateException("Ollama returned a plan outside the allowed limits");
        }

        List<AgentPlan.AgentPlanStep> steps = new ArrayList<>();
        for (int index = 0; index < stepNodes.size(); index++) {
            JsonNode node = stepNodes.get(index);
            AgentPlan.AgentPlanStep decodedStep = decoded.steps().get(index);
            if (!node.isObject() || node.size() != 4
                    || !node.path("title").isTextual()
                    || !node.path("description").isTextual()
                    || !(node.path("toolName").isNull()
                    || node.path("toolName").isTextual())
                    || !(node.path("arguments").isNull()
                    || node.path("arguments").isObject())) {
                throw new IllegalStateException("Ollama returned an invalid plan step shape");
            }
            String title = node.path("title").stringValue();
            String description = node.path("description").stringValue();
            String toolName = node.path("toolName").isNull()
                    ? null
                    : node.path("toolName").stringValue();
            if (!title.equals(decodedStep.title())
                    || !description.equals(decodedStep.description())
                    || !java.util.Objects.equals(toolName, decodedStep.toolName())) {
                throw new IllegalStateException("Ollama returned inconsistent plan data");
            }
            if (title.isBlank() || title.length() > 120
                    || description.isBlank() || description.length() > 1000) {
                throw new IllegalStateException("Ollama returned an invalid plan step");
            }
            if (toolName == null) {
                if (decodedStep.arguments() != null && !decodedStep.arguments().isEmpty()) {
                    throw new IllegalStateException(
                            "Reasoning-only steps cannot include tool arguments");
                }
            } else {
                AgentTool tool = toolRegistry.find(toolName)
                        .orElseThrow(() -> new IllegalStateException(
                                "Ollama referenced an unavailable tool"));
                if (!permittedToolNames.contains(toolName)) {
                    throw new IllegalStateException("Ollama referenced a disabled tool");
                }
                if (!node.path("arguments").isObject() || decodedStep.arguments() == null) {
                    throw new IllegalStateException("Tool arguments are required");
                }
                try {
                    tool.validateArguments(decodedStep.arguments());
                } catch (IllegalArgumentException exception) {
                    throw new IllegalStateException(
                            "Ollama supplied invalid arguments for " + toolName + ": "
                                    + exception.getMessage(),
                            exception);
                }
            }
            steps.add(new AgentPlan.AgentPlanStep(
                    title,
                    description,
                    toolName,
                    decodedStep.arguments(),
                    AgentPlanStepStatus.PENDING,
                    null,
                    null));
        }
        return new AgentPlan(summary, List.copyOf(steps));
    }
}
