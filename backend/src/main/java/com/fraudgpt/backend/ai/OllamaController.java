package com.fraudgpt.backend.ai;

import com.fraudgpt.backend.agent.AgentSandboxRunner;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/models")
public class OllamaController {
    private final OllamaService ollamaService;
    private final AgentSandboxRunner sandboxRunner;

    public OllamaController(
            OllamaService ollamaService,
            AgentSandboxRunner sandboxRunner) {
        this.ollamaService = ollamaService;
        this.sandboxRunner = sandboxRunner;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> listModels() {
        List<String> models = ollamaService.listModels();
        return ResponseEntity.ok(Map.of(
                "models", models,
                "defaultModel", ollamaService.getDefaultModel(),
                "available", !models.isEmpty()));
    }

    @GetMapping("/runtime")
    public ResponseEntity<Map<String, Object>> runtimeStatus() {
        boolean ollamaAvailable = false;
        try {
            ollamaAvailable = !ollamaService.listModels().isEmpty();
        } catch (RuntimeException ignored) {
            ollamaAvailable = false;
        }
        AgentSandboxRunner.SandboxRuntimeStatus sandboxStatus =
                sandboxRunner.checkRuntimeStatus();
        return ResponseEntity.ok(Map.of(
                "ollamaAvailable", ollamaAvailable,
                "ollamaUrl", "local Ollama service",
                "dockerAvailable", sandboxStatus.dockerAvailable(),
                "sandboxImageAvailable", sandboxStatus.sandboxImageAvailable()));
    }
}
