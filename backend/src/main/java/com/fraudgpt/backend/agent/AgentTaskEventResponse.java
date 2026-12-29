package com.fraudgpt.backend.agent;

import java.time.LocalDateTime;

public record AgentTaskEventResponse(
        Long id,
        String eventType,
        String details,
        LocalDateTime createdAt
) {
    public static AgentTaskEventResponse from(AgentTaskEvent event) {
        return new AgentTaskEventResponse(
                event.getId(), event.getEventType(), event.getDetails(), event.getCreatedAt());
    }
}
