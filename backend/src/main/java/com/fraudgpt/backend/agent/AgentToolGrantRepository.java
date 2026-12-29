package com.fraudgpt.backend.agent;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AgentToolGrantRepository extends JpaRepository<AgentToolGrant, Long> {
    List<AgentToolGrant> findAllByUserIdOrderByToolNameAsc(Long userId);
    Optional<AgentToolGrant> findByUserIdAndToolName(Long userId, String toolName);
}
