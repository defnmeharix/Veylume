package com.fraudgpt.backend.agent;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.core.JacksonException;

import java.time.LocalDateTime;
import java.util.List;

public record AgentTaskResponse(
        Long id,
        String objective,
        String modelName,
        AgentTaskStatus status,
        AgentPlan plan,
        String error,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        LocalDateTime startedAt,
        LocalDateTime completedAt,
        List<AgentTaskEventResponse> events
) {
    public static AgentTaskResponse from(
            AgentTask task,
            List<AgentTaskEvent> events,
            ObjectMapper objectMapper) {
        AgentPlan plan = null;
        if (task.getPlanJson() != null) {
            try {
                plan = objectMapper.readValue(task.getPlanJson(), AgentPlan.class);
            } catch (JacksonException exception) {
                throw new IllegalStateException("Stored agent plan is invalid", exception);
            }
        }
        return new AgentTaskResponse(
                task.getId(),
                task.getObjective(),
                task.getModelName(),
                task.getStatus(),
                plan,
                task.getError(),
                task.getCreatedAt(),
                task.getUpdatedAt(),
                task.getStartedAt(),
                task.getCompletedAt(),
                events.stream().map(AgentTaskEventResponse::from).toList());
    }
}
