package com.fraudgpt.backend.user;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateUserPreferencesRequest(
        @Size(max = 150) String defaultModel,
        @Pattern(regexp = "dark|light") String theme,
        @Pattern(regexp = "en-US|ta-IN") String language,
        @Size(max = 150) String voiceName,
        Boolean handsFree,
        Boolean autoSpeak,
        @Size(min = 1, max = 100) String name,
        @Size(max = 72) String currentPassword,
        @Size(min = 8, max = 72) String newPassword
) {}
