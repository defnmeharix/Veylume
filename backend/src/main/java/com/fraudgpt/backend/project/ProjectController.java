package com.fraudgpt.backend.project;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/projects")
public class ProjectController {
    private final ProjectService projectService;
    public ProjectController(ProjectService projectService) { this.projectService = projectService; }

    @GetMapping
    public List<ProjectResponse> list(Authentication auth) { return projectService.list(auth.getName()); }

    @PostMapping
    public ResponseEntity<ProjectResponse> create(@Valid @RequestBody ProjectRequest request, Authentication auth) {
        return ResponseEntity.status(HttpStatus.CREATED).body(projectService.create(auth.getName(), request.name()));
    }

    @PutMapping("/{projectId}")
    public ProjectResponse rename(@PathVariable Long projectId, @Valid @RequestBody ProjectRequest request, Authentication auth) {
        return projectService.rename(projectId, auth.getName(), request.name());
    }

    @DeleteMapping("/{projectId}")
    public ResponseEntity<Void> delete(@PathVariable Long projectId, Authentication auth) {
        projectService.delete(projectId, auth.getName());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{projectId}/chats")
    public ResponseEntity<com.fraudgpt.backend.chat.ConversationResponse> createConversation(
            @PathVariable Long projectId, Authentication auth) {
        var conversation = projectService.createConversation(projectId, auth.getName());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(com.fraudgpt.backend.chat.ConversationResponse.from(conversation));
    }

    @GetMapping("/{projectId}/chats")
    public List<com.fraudgpt.backend.chat.ConversationResponse> conversations(@PathVariable Long projectId, Authentication auth) {
        return projectService.conversations(projectId, auth.getName());
    }
}
