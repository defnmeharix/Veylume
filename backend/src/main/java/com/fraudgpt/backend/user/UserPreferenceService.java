package com.fraudgpt.backend.user;

import com.fraudgpt.backend.ai.OllamaService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.crypto.password.PasswordEncoder;

@Service
public class UserPreferenceService {

    private final UserRepository userRepository;
    private final OllamaService ollamaService;
    private final PasswordEncoder passwordEncoder;

    public UserPreferenceService(
            UserRepository userRepository,
            OllamaService ollamaService,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.ollamaService = ollamaService;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public UserPreferenceResponse getPreferences(String email) {
        User user = requireUser(email);
        return toResponse(user);
    }

    @Transactional
    public PreferenceUpdateResult updatePreferencesWithSession(
            String email,
            UpdateUserPreferencesRequest request) {
        User user = requireUser(email);
        boolean passwordChanged = false;
        if (request.defaultModel() != null) {
            if (!request.defaultModel().isBlank()
                    && !ollamaService.isModelAvailable(request.defaultModel())) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Selected Ollama model is unavailable");
            }
            user.setDefaultModel(
                    request.defaultModel().isBlank() ? null : request.defaultModel());
        }
        if (request.theme() != null) user.setTheme(request.theme());
        if (request.language() != null) user.setLanguage(request.language());
        if (request.voiceName() != null) {
            user.setVoiceName(request.voiceName().isBlank() ? null : request.voiceName());
        }
        if (request.handsFree() != null) user.setHandsFree(request.handsFree());
        if (request.autoSpeak() != null) user.setAutoSpeak(request.autoSpeak());
        if (request.name() != null) user.setName(request.name().trim());
        if (request.currentPassword() != null || request.newPassword() != null) {
            if (request.currentPassword() == null || request.newPassword() == null
                    || !passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Current password is incorrect");
            }
            user.setPassword(passwordEncoder.encode(request.newPassword()));
            user.incrementTokenVersion();
            passwordChanged = true;
        }
        User saved = userRepository.save(user);
        return new PreferenceUpdateResult(
                toResponse(saved), passwordChanged, saved.getTokenVersion());
    }

    @Transactional
    public UserPreferenceResponse updatePreferences(
            String email,
            UpdateUserPreferencesRequest request) {
        return updatePreferencesWithSession(email, request).preferences();
    }

    public record PreferenceUpdateResult(
            UserPreferenceResponse preferences,
            boolean passwordChanged,
            long tokenVersion
    ) {}

    private User requireUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "User not found"));
    }

    private UserPreferenceResponse toResponse(User user) {
        return new UserPreferenceResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getDefaultModel(),
                user.getTheme(),
                user.getLanguage(),
                user.getVoiceName(),
                user.isHandsFree(),
                user.isAutoSpeak(),
                true);
    }
}
