package com.fraudgpt.backend.agent;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AgentTaskEventRepository extends JpaRepository<AgentTaskEvent, Long> {
    List<AgentTaskEvent> findAllByTaskIdOrderByCreatedAtAsc(Long taskId);
}
