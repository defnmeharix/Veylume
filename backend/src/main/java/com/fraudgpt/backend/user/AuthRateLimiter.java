package com.fraudgpt.backend.user;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class AuthRateLimiter {

    private static final Duration WINDOW = Duration.ofMinutes(5);
    private static final Duration GUEST_WINDOW = Duration.ofMinutes(10);
    private static final int MAX_LOGIN_PER_IP_AND_EMAIL = 10;
    private static final int MAX_AUTH_PER_IP = 30;
    private static final int MAX_REGISTER_PER_IP = 10;
    private static final int MAX_GUEST_PER_IP = 20;
    private static final int MAX_TRACKED_KEYS = 10_000;

    private final ConcurrentHashMap<String, Deque<Instant>> buckets =
            new ConcurrentHashMap<>();

    public void checkLogin(String clientAddress, String email) {
        Instant now = Instant.now();
        String ip = normalizeAddress(clientAddress);
        String normalizedEmail = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        checkLimit("login:ip:" + ip, MAX_AUTH_PER_IP, now);
        checkLimit("login:pair:" + ip + ":" + normalizedEmail, MAX_LOGIN_PER_IP_AND_EMAIL, now);
    }

    public void checkRegister(String clientAddress) {
        Instant now = Instant.now();
        String ip = normalizeAddress(clientAddress);
        checkLimit("register:ip:" + ip, MAX_REGISTER_PER_IP, now);
        checkLimit("auth:ip:" + ip, MAX_AUTH_PER_IP, now);
    }

    public void checkGuest(String clientAddress) {
        Instant now = Instant.now();
        String ip = normalizeAddress(clientAddress);
        checkLimit("guest:ip:" + ip, MAX_GUEST_PER_IP, now, GUEST_WINDOW,
                "Guest rate limit reached. Please wait a bit or create a free account.");
    }

    private void checkLimit(String key, int maxAttempts, Instant now) {
        checkLimit(key, maxAttempts, now, WINDOW,
                "Too many authentication attempts. Please try again later.");
    }

    private void checkLimit(String key, int maxAttempts, Instant now, Duration window, String message) {
        if (buckets.size() > MAX_TRACKED_KEYS) {
            pruneExpired(now);
        }
        if (buckets.size() > MAX_TRACKED_KEYS && !buckets.containsKey(key)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, message);
        }
        Deque<Instant> timestamps = buckets.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        Instant cutoff = now.minus(window);
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst().isBefore(cutoff)) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxAttempts) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, message);
            }
            timestamps.addLast(now);
        }
    }

    private void pruneExpired(Instant now) {
        Instant cutoff = now.minus(WINDOW);
        buckets.entrySet().removeIf(entry -> {
            Deque<Instant> timestamps = entry.getValue();
            synchronized (timestamps) {
                while (!timestamps.isEmpty() && timestamps.peekFirst().isBefore(cutoff)) {
                    timestamps.pollFirst();
                }
                return timestamps.isEmpty();
            }
        });
    }

    private String normalizeAddress(String clientAddress) {
        if (clientAddress == null || clientAddress.isBlank()) {
            return "unknown";
        }
        return clientAddress.trim();
    }
}
