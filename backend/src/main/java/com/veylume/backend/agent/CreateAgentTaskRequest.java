package com.veylume.backend.agent;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

public record CreateAgentTaskRequest(
        @NotBlank @Size(max = 4000) String objective,
        Long conversationId,
        List<Long> attachmentIds
) {}
