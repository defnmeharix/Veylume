package com.fraudgpt.backend.agent;

import com.fraudgpt.backend.user.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class AgentToolExecutor {

    private static final Logger log = LoggerFactory.getLogger(AgentToolExecutor.class);
    private static final int MAX_RESULT_BYTES = 64 * 1024;
    private static final long CANCELLATION_POLL_NANOS = TimeUnit.MILLISECONDS.toNanos(100);

    private final AgentToolRegistry toolRegistry;
    private final AgentPermissionManager permissionManager;
    private final AgentTaskRepository taskRepository;
    private final AgentTaskEventRepository eventRepository;
    private final ThreadPoolTaskExecutor executor;
    private final ObjectMapper objectMapper;

    public AgentToolExecutor(
            AgentToolRegistry toolRegistry,
            AgentPermissionManager permissionManager,
            AgentTaskRepository taskRepository,
            AgentTaskEventRepository eventRepository,
            @Qualifier("agentToolExecutionPool") ThreadPoolTaskExecutor executor,
            ObjectMapper objectMapper) {
        this.toolRegistry = toolRegistry;
        this.permissionManager = permissionManager;
        this.taskRepository = taskRepository;
        this.eventRepository = eventRepository;
        this.executor = executor;
        this.objectMapper = objectMapper;
    }

    public Map<String, Object> execute(
            User user,
            Long taskId,
            String toolName,
            Map<String, Object> arguments,
            boolean explicitlyApproved,
            AtomicBoolean cancellationRequested) throws InterruptedException {
        Objects.requireNonNull(user);
        Objects.requireNonNull(taskId);
        Objects.requireNonNull(arguments);
        Objects.requireNonNull(cancellationRequested);

        AgentTask task = taskRepository.findByIdAndUserId(taskId, user.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Agent task not found"));
        if (task.getStatus() != AgentTaskStatus.RUNNING
                || cancellationRequested.get()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Agent task is not active");
        }

        AgentTool tool = toolRegistry.find(toolName)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Agent tool is not registered"));
        AgentToolDefinition definition = tool.definition();
        AgentPermissionDecision decision =
                permissionManager.authorize(user, definition, explicitlyApproved);
        if (decision == AgentPermissionDecision.DENIED) {
            recordEvent(task, "TOOL_DENIED", Map.of(
                    "tool", toolName,
                    "reason", "Permission is not enabled"));
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Agent tool permission is disabled");
        }
        if (decision == AgentPermissionDecision.APPROVAL_REQUIRED) {
            recordEvent(task, "TOOL_APPROVAL_REQUIRED", Map.of(
                    "tool", toolName,
                    "permission", definition.permission()));
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Explicit approval is required for this operation");
        }

        String argumentJson = encode(arguments);
        int argumentBytes = argumentJson.getBytes(StandardCharsets.UTF_8).length;
        if (argumentBytes > definition.maxArgumentBytes()) {
            throw new ResponseStatusException(
                    HttpStatus.PAYLOAD_TOO_LARGE, "Agent tool arguments exceed the allowed limit");
        }
        recordEvent(task, "TOOL_REQUESTED", Map.of(
                "tool", toolName,
                "permission", definition.permission(),
                "arguments", argumentJson));

        long deadlineNanos = System.nanoTime()
                + TimeUnit.SECONDS.toNanos(definition.maxExecutionSeconds());
        Instant deadline = Instant.now().plusSeconds(definition.maxExecutionSeconds());
        AgentToolContext context = new AgentToolContext(deadline, cancellationRequested::get);
        FutureTask<Map<String, Object>> future = new FutureTask<>(
                () -> tool.execute(arguments, context));
        try {
            executor.execute(future);
        } catch (RejectedExecutionException exception) {
            recordEvent(task, "TOOL_FAILED", Map.of(
                    "tool", toolName,
                    "error", "Agent tool execution queue is full"));
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS, "Agent tool execution queue is full");
        }

        try {
            Map<String, Object> result = awaitResult(future, deadlineNanos, cancellationRequested);
            if (result == null) {
                throw new IllegalStateException("Agent tool returned no result");
            }
            String resultJson = encode(result);
            if (resultJson.getBytes(StandardCharsets.UTF_8).length > MAX_RESULT_BYTES) {
                throw new IllegalStateException("Agent tool result exceeds the allowed limit");
            }
            recordEvent(task, "TOOL_RESULT", Map.of(
                    "tool", toolName,
                    "result", resultJson));
            return result;
        } catch (TimeoutException exception) {
            future.cancel(true);
            recordEvent(task, "TOOL_FAILED", Map.of(
                    "tool", toolName,
                    "error", "Agent tool execution timed out"));
            throw new ResponseStatusException(
                    HttpStatus.GATEWAY_TIMEOUT, "Agent tool execution timed out");
        } catch (CancellationException exception) {
            future.cancel(true);
            recordEvent(task, "TOOL_CANCELLED", Map.of("tool", toolName));
            throw exception;
        } catch (ExecutionException exception) {
            Throwable cause = exception.getCause();
            String message;
            if (cause instanceof IllegalArgumentException || cause instanceof IllegalStateException) {
                message = redactHostPaths(cause.getMessage());
            } else {
                log.error("Unexpected failure in agent tool {} for task {}", toolName, taskId, cause);
                message = "Agent tool execution failed";
            }
            recordEvent(task, "TOOL_FAILED", Map.of(
                    "tool", toolName,
                    "error", truncate(message)));
            if (cause instanceof IllegalArgumentException || cause instanceof IllegalStateException) {
                throw (RuntimeException) cause;
            }
            throw new IllegalStateException("Agent tool execution failed");
        } catch (RuntimeException exception) {
            log.warn("Agent tool {} failed for task {}", toolName, taskId, exception);
            recordEvent(task, "TOOL_FAILED", Map.of(
                    "tool", toolName,
                    "error", truncate(redactHostPaths(exception.getMessage()))));
            throw exception;
        } catch (InterruptedException exception) {
            future.cancel(true);
            Thread.currentThread().interrupt();
            recordEvent(task, "TOOL_CANCELLED", Map.of("tool", toolName));
            throw exception;
        }
    }

    private Map<String, Object> awaitResult(
            Future<Map<String, Object>> future,
            long deadlineNanos,
            AtomicBoolean cancellationRequested)
            throws InterruptedException, ExecutionException, TimeoutException {
        while (true) {
            if (cancellationRequested.get()) {
                throw new CancellationException("Agent tool execution was cancelled");
            }
            long remainingNanos = deadlineNanos - System.nanoTime();
            if (remainingNanos <= 0) {
                throw new TimeoutException("Agent tool execution timed out");
            }
            try {
                return future.get(Math.min(remainingNanos, CANCELLATION_POLL_NANOS),
                        TimeUnit.NANOSECONDS);
            } catch (TimeoutException exception) {
                if (System.nanoTime() >= deadlineNanos) throw exception;
            }
        }
    }

    private String encode(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Could not encode agent tool data", exception);
        }
    }

    private void recordEvent(AgentTask task, String type, Map<String, Object> details) {
        AgentTaskEvent event = new AgentTaskEvent();
        event.setTask(task);
        event.setEventType(type);
        event.setDetails(encode(details));
        eventRepository.save(event);
    }

    private String truncate(String value) {
        if (value == null || value.isBlank()) {
            return "Agent tool execution failed";
        }
        return value.length() > 1000 ? value.substring(0, 1000) : value;
    }

    private String redactHostPaths(String value) {
        if (value == null || value.isBlank()) {
            return "Agent tool execution failed";
        }
        return value
                .replaceAll("/(?:Users|home|private|var|tmp)/[A-Za-z0-9._/@-]+", "<path>")
                .replaceAll("[A-Za-z]:\\\\[A-Za-z0-9._\\\\-]+", "<path>");
    }
}
