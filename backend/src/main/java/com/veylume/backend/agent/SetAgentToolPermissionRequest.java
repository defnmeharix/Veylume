package com.veylume.backend.agent;

import jakarta.validation.constraints.NotNull;

public record SetAgentToolPermissionRequest(@NotNull Boolean enabled) {}
