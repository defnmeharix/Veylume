package com.fraudgpt.backend.user;

public record UserPreferenceResponse(
        Long id,
        String name,
        String email,
        String defaultModel,
        String theme,
        String language,
        String voiceName,
        boolean handsFree,
        boolean autoSpeak,
        boolean authenticated
) {}
