package com.fraudgpt.backend.chat;

import java.time.LocalDateTime;

public record MessageResponse(
        Long id,
        Long conversationId,
        Message.Role role,
        String content,
        LocalDateTime createdAt
) {
    public static MessageResponse from(Message message) {
        return new MessageResponse(
                message.getId(),
                message.getConversation().getId(),
                message.getRole(),
                message.getContent(),
                message.getCreatedAt()
        );
    }
}
