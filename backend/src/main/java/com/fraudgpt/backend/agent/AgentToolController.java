package com.fraudgpt.backend.agent;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/agent/tools")
public class AgentToolController {

    private final AgentPermissionManager permissionManager;

    public AgentToolController(AgentPermissionManager permissionManager) {
        this.permissionManager = permissionManager;
    }

    @GetMapping
    public ResponseEntity<List<AgentToolPermissionResponse>> listTools(
            Authentication authentication) {
        return ResponseEntity.ok(permissionManager.listPermissions(authentication.getName()));
    }

    @PutMapping("/{toolName}/permission")
    public ResponseEntity<AgentToolPermissionResponse> setPermission(
            @PathVariable String toolName,
            @Valid @RequestBody SetAgentToolPermissionRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(permissionManager.setPermission(
                authentication.getName(), toolName, request.enabled()));
    }
}
