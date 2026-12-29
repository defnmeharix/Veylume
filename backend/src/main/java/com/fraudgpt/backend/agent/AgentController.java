package com.fraudgpt.backend.agent;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/agent/tasks")
public class AgentController {

    private final AgentTaskService taskService;

    public AgentController(AgentTaskService taskService) {
        this.taskService = taskService;
    }

    @PostMapping
    public ResponseEntity<AgentTaskResponse> createTask(
            @Valid @RequestBody CreateAgentTaskRequest request,
            Authentication authentication) {
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(taskService.createTask(request, authentication.getName()));
    }

    @GetMapping
    public ResponseEntity<List<AgentTaskResponse>> listTasks(Authentication authentication) {
        return ResponseEntity.ok(taskService.listTasks(authentication.getName()));
    }

    @GetMapping("/{taskId}")
    public ResponseEntity<AgentTaskResponse> getTask(
            @PathVariable Long taskId,
            Authentication authentication) {
        return ResponseEntity.ok(taskService.getTask(taskId, authentication.getName()));
    }

    @PostMapping("/{taskId}/cancel")
    public ResponseEntity<AgentTaskResponse> cancelTask(
            @PathVariable Long taskId,
            Authentication authentication) {
        return ResponseEntity.ok(taskService.cancelTask(taskId, authentication.getName()));
    }

    @PostMapping("/{taskId}/steps/{stepIndex}/execute")
    public ResponseEntity<AgentTaskResponse> executeStep(
            @PathVariable Long taskId,
            @PathVariable int stepIndex,
            Authentication authentication) {
        return ResponseEntity.ok(taskService.executeStep(
                taskId, stepIndex, authentication.getName()));
    }
}
