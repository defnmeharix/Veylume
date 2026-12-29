package com.fraudgpt.backend.document;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DocumentAttachmentRepository
        extends JpaRepository<DocumentAttachment, Long> {
    List<DocumentAttachment> findAllByUserIdOrderByCreatedAtDesc(Long userId);
    List<DocumentAttachment> findAllByConversationIdAndUserIdOrderByCreatedAtAsc(
            Long conversationId, Long userId);
    List<DocumentAttachment> findAllByConversationId(Long conversationId);
    Optional<DocumentAttachment> findByIdAndUserId(Long id, Long userId);
    void deleteAllByConversationId(Long conversationId);
}
