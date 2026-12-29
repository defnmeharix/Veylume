package com.fraudgpt.backend.agent;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.time.LocalDateTime;

public interface AgentTaskRepository extends JpaRepository<AgentTask, Long> {
    Optional<AgentTask> findByIdAndUserId(Long id, Long userId);
    List<AgentTask> findAllByUserIdOrderByCreatedAtDesc(Long userId);
    List<AgentTask> findAllByStatusIn(List<AgentTaskStatus> statuses);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Transactional
    @Query("""
            update AgentTask task
            set task.status = :running, task.startedAt = :now, task.updatedAt = :now
            where task.id = :id and task.status = :pending
            """)
    int claimForExecution(
            @Param("id") Long id,
            @Param("pending") AgentTaskStatus pending,
            @Param("running") AgentTaskStatus running,
            @Param("now") LocalDateTime now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Transactional
    @Query("""
            update AgentTask task
            set task.status = :cancelled, task.completedAt = :now, task.updatedAt = :now
            where task.id = :id and task.status in (:pending, :running)
            """)
    int cancelIfActive(
            @Param("id") Long id,
            @Param("pending") AgentTaskStatus pending,
            @Param("running") AgentTaskStatus running,
            @Param("cancelled") AgentTaskStatus cancelled,
            @Param("now") LocalDateTime now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Transactional
    @Query("""
            update AgentTask task
            set task.planJson = :planJson, task.status = :completed,
                task.completedAt = :now, task.updatedAt = :now
            where task.id = :id and task.status = :running
            """)
    int completeIfRunning(
            @Param("id") Long id,
            @Param("running") AgentTaskStatus running,
            @Param("completed") AgentTaskStatus completed,
            @Param("planJson") String planJson,
            @Param("now") LocalDateTime now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Transactional
    @Query("""
            update AgentTask task
            set task.status = :running, task.planJson = :claimedPlan,
                task.completedAt = null, task.updatedAt = :now
            where task.id = :id and task.user.id = :userId
                and task.status = :completed and task.planJson = :expectedPlan
            """)
    int claimPlannedStep(
            @Param("id") Long id,
            @Param("userId") Long userId,
            @Param("completed") AgentTaskStatus completed,
            @Param("running") AgentTaskStatus running,
            @Param("expectedPlan") String expectedPlan,
            @Param("claimedPlan") String claimedPlan,
            @Param("now") LocalDateTime now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Transactional
    @Query("""
            update AgentTask task
            set task.status = :completed, task.planJson = :resultPlan,
                task.completedAt = :now, task.updatedAt = :now
            where task.id = :id and task.user.id = :userId
                and task.status = :running and task.planJson = :claimedPlan
            """)
    int finishPlannedStep(
            @Param("id") Long id,
            @Param("userId") Long userId,
            @Param("running") AgentTaskStatus running,
            @Param("completed") AgentTaskStatus completed,
            @Param("claimedPlan") String claimedPlan,
            @Param("resultPlan") String resultPlan,
            @Param("now") LocalDateTime now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Transactional
    @Query("""
            update AgentTask task
            set task.planJson = :resultPlan, task.updatedAt = :now
            where task.id = :id and task.user.id = :userId
                and task.status = :cancelled and task.planJson = :claimedPlan
            """)
    int finishCancelledPlannedStep(
            @Param("id") Long id,
            @Param("userId") Long userId,
            @Param("cancelled") AgentTaskStatus cancelled,
            @Param("claimedPlan") String claimedPlan,
            @Param("resultPlan") String resultPlan,
            @Param("now") LocalDateTime now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Transactional
    @Query("""
            update AgentTask task
            set task.error = :error, task.status = :failed,
                task.completedAt = :now, task.updatedAt = :now
            where task.id = :id and task.status = :running
            """)
    int failIfRunning(
            @Param("id") Long id,
            @Param("running") AgentTaskStatus running,
            @Param("failed") AgentTaskStatus failed,
            @Param("error") String error,
            @Param("now") LocalDateTime now);
}
