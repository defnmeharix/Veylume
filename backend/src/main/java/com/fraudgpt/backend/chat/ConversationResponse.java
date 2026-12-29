package com.fraudgpt.backend.chat;

import java.time.LocalDateTime;

public record ConversationResponse(Long id, String title, LocalDateTime createdAt,
        LocalDateTime updatedAt, Long projectId, String modelName) {
    public static ConversationResponse from(Conversation conversation) {
        return new ConversationResponse(conversation.getId(), conversation.getTitle(),
                conversation.getCreatedAt(), conversation.getUpdatedAt(),
                conversation.getProject() == null ? null : conversation.getProject().getId(),
                conversation.getModelName());
    }
}
