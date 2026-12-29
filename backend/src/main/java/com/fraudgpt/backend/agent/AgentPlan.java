package com.fraudgpt.backend.agent;

import java.util.List;
import java.util.Map;

public record AgentPlan(String summary, List<AgentPlanStep> steps) {
    public record AgentPlanStep(
            String title,
            String description,
            String toolName,
            Map<String, Object> arguments,
            AgentPlanStepStatus status,
            Map<String, Object> result,
            String error
    ) {}
}
