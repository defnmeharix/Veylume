package com.fraudgpt.backend.user;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;
    private final AuthService authService;
    private final AuthRateLimiter rateLimiter;
    private final long jwtExpiration;
    private final boolean cookieSecure;

    public AuthController(
            UserService userService,
            AuthService authService,
            AuthRateLimiter rateLimiter,
            @Value("${fraudgpt.jwt.expiration}") long jwtExpiration,
            @Value("${fraudgpt.auth.cookie-secure:false}") boolean cookieSecure) {

        this.userService = userService;
        this.authService = authService;
        this.rateLimiter = rateLimiter;
        this.jwtExpiration = jwtExpiration;
        this.cookieSecure = cookieSecure;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public RegisterResponse register(
            @Valid @RequestBody RegisterRequest request,
            HttpServletRequest httpRequest) {

        rateLimiter.checkRegister(httpRequest.getRemoteAddr());
        User user = userService.register(request);

        return new RegisterResponse(
                user.getId(),
                user.getName(),
                user.getEmail()
        );
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest) {
        rateLimiter.checkLogin(httpRequest.getRemoteAddr(), request.getEmail());
        AuthService.LoginResponse login = authService.login(request);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, accessCookie(login.token()).toString())
                .body(new LoginResponse(login.id(), login.name(), login.email()));
    }

    @GetMapping("/csrf")
    public CsrfResponse csrf(@RequestAttribute("_csrf") CsrfToken token) {
        return new CsrfResponse(token.getToken());
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(Authentication authentication) {
        if (authentication != null && authentication.getName() != null) {
            authService.revokeTokens(authentication.getName());
        }
        ResponseCookie expiredCookie = AuthService.buildExpiredAccessCookie(cookieSecure);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, expiredCookie.toString())
                .build();
    }

    private ResponseCookie accessCookie(String token) {
        return AuthService.buildAccessCookie(token, jwtExpiration, cookieSecure);
    }

    public record LoginResponse(Long id, String name, String email) {}
    public record CsrfResponse(String token) {}

    public record RegisterResponse(
            Long id,
            String name,
            String email
    ) {}
}