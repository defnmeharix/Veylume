package com.fraudgpt.backend.user;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final long jwtExpiration;
    private final boolean cookieSecure;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            @Value("${fraudgpt.jwt.expiration}") long jwtExpiration,
            @Value("${fraudgpt.auth.cookie-secure:false}") boolean cookieSecure) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.jwtExpiration = jwtExpiration;
        this.cookieSecure = cookieSecure;
    }

    public LoginResponse login(LoginRequest request) {

        String email = request.getEmail().trim().toLowerCase();

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException("Invalid email or password"));

        if (!passwordEncoder.matches(
                request.getPassword(),
                user.getPassword())) {

            throw new IllegalArgumentException(
                    "Invalid email or password");
        }

        String token = jwtService.generateToken(user.getEmail(), user.getTokenVersion());

        return new LoginResponse(
                token,
                user.getId(),
                user.getName(),
                user.getEmail()
        );
    }

    @Transactional
    public void revokeTokens(String email) {
        userRepository.findByEmail(email).ifPresent(user -> {
            user.incrementTokenVersion();
            userRepository.save(user);
        });
    }

    public String issueFreshToken(String email, long tokenVersion) {
        return jwtService.generateToken(email, tokenVersion);
    }

    public ResponseCookie accessCookie(String token) {
        return buildAccessCookie(token, jwtExpiration, cookieSecure);
    }

    static ResponseCookie buildAccessCookie(
            String token,
            long expirationMillis,
            boolean secure) {
        return ResponseCookie
                .from(JwtAuthenticationFilter.AUTH_COOKIE_NAME, token)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Strict")
                .path("/api")
                .maxAge(Duration.ofMillis(expirationMillis))
                .build();
    }

    static ResponseCookie buildExpiredAccessCookie(boolean secure) {
        return ResponseCookie
                .from(JwtAuthenticationFilter.AUTH_COOKIE_NAME, "")
                .httpOnly(true)
                .secure(secure)
                .sameSite("Strict")
                .path("/api")
                .maxAge(Duration.ZERO)
                .build();
    }

    public record LoginResponse(
            String token,
            Long id,
            String name,
            String email
    ) {}
}