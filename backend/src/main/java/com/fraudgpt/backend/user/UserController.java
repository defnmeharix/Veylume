package com.fraudgpt.backend.user;

import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserPreferenceService preferenceService;
    private final AuthService authService;

    public UserController(
            UserPreferenceService preferenceService,
            AuthService authService) {
        this.preferenceService = preferenceService;
        this.authService = authService;
    }

    @GetMapping("/me")
    public ResponseEntity<UserPreferenceResponse> getCurrentUser(
            Authentication authentication) {
        return ResponseEntity.ok(preferenceService.getPreferences(authentication.getName()));
    }

    @PutMapping("/me/preferences")
    public ResponseEntity<UserPreferenceResponse> updatePreferences(
            @Valid @RequestBody UpdateUserPreferencesRequest request,
            Authentication authentication) {
        UserPreferenceService.PreferenceUpdateResult result =
                preferenceService.updatePreferencesWithSession(
                        authentication.getName(), request);
        ResponseEntity.BodyBuilder response = ResponseEntity.ok();
        if (result.passwordChanged()) {
            String freshToken = authService.issueFreshToken(
                    result.preferences().email(), result.tokenVersion());
            response.header(
                    HttpHeaders.SET_COOKIE,
                    authService.accessCookie(freshToken).toString());
        }
        return response.body(result.preferences());
    }
}