package com.fraudgpt.backend.project;

import java.time.LocalDateTime;

public record ProjectResponse(Long id, String name, LocalDateTime createdAt, LocalDateTime updatedAt) {
    public static ProjectResponse from(Project project) {
        return new ProjectResponse(project.getId(), project.getName(), project.getCreatedAt(), project.getUpdatedAt());
    }
}
