package com.fraudgpt.backend.chat;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ModelSelectionRequest(
        @NotBlank(message = "Model name is required")
        @Size(max = 150, message = "Model name is too long")
        String modelName) {}
