package com.fraudgpt.backend.user;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.util.Date;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    private final SecretKey signingKey;
    private final long expiration;

    public JwtService(
            @Value("${fraudgpt.jwt.secret}") String secret,
            @Value("${fraudgpt.jwt.expiration}") long expiration) {

        byte[] keyBytes = Decoders.BASE64.decode(secret);

        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
        this.expiration = expiration;
    }

    static final String TOKEN_VERSION_CLAIM = "ver";

    public String generateToken(String email) {
        return generateToken(email, 0L);
    }

    public String generateToken(String email, long tokenVersion) {

        Date now = new Date();
        Date expiry = new Date(now.getTime() + expiration);

        return Jwts.builder()
                .subject(email)
                .claim(TOKEN_VERSION_CLAIM, tokenVersion)
                .issuedAt(now)
                .expiration(expiry)
                .signWith(signingKey)
                .compact();
    }

    public String extractEmail(String token) {
        return extractClaims(token).getSubject();
    }

    public Long extractTokenVersion(String token) {
        Object version = extractClaims(token).get(TOKEN_VERSION_CLAIM);
        if (version instanceof Number number) {
            return number.longValue();
        }
        return null;
    }

    public boolean isTokenValid(String token, String email) {

        String tokenEmail = extractEmail(token);

        return tokenEmail.equals(email);
    }

    public boolean isTokenValid(String token, String email, long expectedTokenVersion) {
        Claims claims = extractClaims(token);
        String tokenEmail = claims.getSubject();
        Object version = claims.get(TOKEN_VERSION_CLAIM);
        return email.equals(tokenEmail)
                && version instanceof Number number
                && number.longValue() == expectedTokenVersion;
    }

    private Claims extractClaims(String token) {

        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}