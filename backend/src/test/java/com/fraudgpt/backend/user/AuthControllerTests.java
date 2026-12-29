package com.fraudgpt.backend.user;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.server.ResponseStatusException;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthControllerTests {

    @Test
    void csrfReturnsTheRequestScopedMaskedToken() {
        AuthController controller = new AuthController(
                mock(UserService.class),
                mock(AuthService.class),
                new AuthRateLimiter(),
                86_400_000,
                true);
        CsrfToken token = mock(CsrfToken.class);
        when(token.getToken()).thenReturn("masked-token");

        assertEquals("masked-token", controller.csrf(token).token());
    }

    @Test
    void loginSetsHttpOnlyCookieWithoutReturningTheJwt() {
        UserService userService = mock(UserService.class);
        AuthService authService = mock(AuthService.class);
        when(authService.login(org.mockito.ArgumentMatchers.any()))
                .thenReturn(new AuthService.LoginResponse(
                        "signed-token", 7L, "Test User", "test@example.invalid"));
        AuthController controller = new AuthController(
                userService, authService, new AuthRateLimiter(), 86_400_000, true);
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRemoteAddr()).thenReturn("127.0.0.1");

        ResponseEntity<AuthController.LoginResponse> response =
                controller.login(new LoginRequest(), request);

        String cookie = response.getHeaders().getFirst(HttpHeaders.SET_COOKIE);
        assertEquals(200, response.getStatusCode().value());
        assertEquals("test@example.invalid", response.getBody().email());
        assertFalse(response.getBody().toString().contains("signed-token"));
        assertTrue(cookie.contains("HttpOnly"));
        assertTrue(cookie.contains("Secure"));
        assertTrue(cookie.contains("SameSite=Strict"));
        assertTrue(cookie.contains("Path=/api"));
    }

    @Test
    void logoutRevokesTokensAndExpiresAuthCookie() {
        AuthService authService = mock(AuthService.class);
        AuthController controller = new AuthController(
                mock(UserService.class), authService, new AuthRateLimiter(), 86_400_000, true);
        Authentication authentication = mock(Authentication.class);
        when(authentication.getName()).thenReturn("user@example.invalid");

        ResponseEntity<Void> response = controller.logout(authentication);

        verify(authService).revokeTokens("user@example.invalid");
        String cookie = response.getHeaders().getFirst(HttpHeaders.SET_COOKIE);
        assertEquals(204, response.getStatusCode().value());
        assertTrue(cookie.contains("Max-Age=0"));
        assertTrue(cookie.contains("HttpOnly"));
        assertTrue(cookie.contains("Secure"));
    }

    @Test
    void rateLimiterBlocksExcessiveLoginAttempts() {
        AuthRateLimiter limiter = new AuthRateLimiter();
        for (int i = 0; i < 10; i++) {
            limiter.checkLogin("127.0.0.1", "user@example.invalid");
        }
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> limiter.checkLogin("127.0.0.1", "user@example.invalid"));
        assertEquals(429, exception.getStatusCode().value());
    }

    @Test
    void jwtTokenValidationChecksTokenVersionClaim() {
        String secret = Base64.getEncoder().encodeToString(new byte[48]);
        JwtService jwtService = new JwtService(secret, 60_000);
        String token = jwtService.generateToken("user@example.invalid", 2L);

        assertTrue(jwtService.isTokenValid(token, "user@example.invalid", 2L));
        assertFalse(jwtService.isTokenValid(token, "user@example.invalid", 3L));
        assertFalse(jwtService.isTokenValid(token, "other@example.invalid", 2L));
    }
}
