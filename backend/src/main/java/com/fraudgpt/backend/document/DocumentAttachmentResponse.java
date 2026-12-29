package com.fraudgpt.backend.document;

import java.time.LocalDateTime;

public record DocumentAttachmentResponse(
        Long id,
        Long conversationId,
        String name,
        String mediaType,
        long sizeBytes,
        String status,
        String preview,
        LocalDateTime createdAt
) {
    public static DocumentAttachmentResponse from(DocumentAttachment attachment) {
        String text = attachment.getExtractedText();
        String preview = text == null
                ? ""
                : text.length() <= 500 ? text : text.substring(0, 500) + "…";
        return new DocumentAttachmentResponse(
                attachment.getId(),
                attachment.getConversation() == null
                        ? null : attachment.getConversation().getId(),
                attachment.getOriginalName(),
                attachment.getMediaType(),
                attachment.getSizeBytes(),
                attachment.getStatus(),
                preview,
                attachment.getCreatedAt());
    }
}
