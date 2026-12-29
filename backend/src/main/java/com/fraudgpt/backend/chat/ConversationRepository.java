package com.fraudgpt.backend.chat;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ConversationRepository
        extends JpaRepository<Conversation, Long> {

    List<Conversation> findAllByUserIdOrderByUpdatedAtDesc(Long userId);

    Optional<Conversation> findByIdAndUserId(Long id, Long userId);

    List<Conversation> findAllByProjectIdAndUserIdOrderByUpdatedAtDesc(Long projectId, Long userId);

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query("update Conversation c set c.project = null where c.project.id = :projectId and c.user.id = :userId")
    int unassignProject(@org.springframework.data.repository.query.Param("projectId") Long projectId,
                        @org.springframework.data.repository.query.Param("userId") Long userId);
    boolean existsByProjectIdAndUserId(Long projectId, Long userId);
}