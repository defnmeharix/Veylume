package com.fraudgpt.backend.agent;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "agent_task_events")
public class AgentTaskEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "agent_task_id", nullable = false)
    private AgentTask task;

    @Column(nullable = false, length = 40)
    private String eventType;

    @Column(columnDefinition = "TEXT")
    private String details;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public AgentTask getTask() { return task; }
    public void setTask(AgentTask task) { this.task = task; }
    public String getEventType() { return eventType; }
    public void setEventType(String eventType) { this.eventType = eventType; }
    public String getDetails() { return details; }
    public void setDetails(String details) { this.details = details; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
