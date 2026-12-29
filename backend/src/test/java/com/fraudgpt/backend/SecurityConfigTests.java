package com.fraudgpt.backend;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SecurityConfigTests {

    @Test
    void acceptsCommaSeparatedExplicitOrigins() {
        assertEquals(
                List.of("http://localhost:5173", "https://app.example.com"),
                SecurityConfig.parseAllowedOrigins(
                        "http://localhost:5173, https://app.example.com"));
    }

    @Test
    void rejectsWildcardOriginsAndPaths() {
        assertThrows(
                IllegalArgumentException.class,
                () -> SecurityConfig.parseAllowedOrigins("*"));
        assertThrows(
                IllegalArgumentException.class,
                () -> SecurityConfig.parseAllowedOrigins("https://app.example.com/path"));
    }

    @Test
    void rejectsEmptyOriginEntries() {
        assertThrows(
                IllegalArgumentException.class,
                () -> SecurityConfig.parseAllowedOrigins(
                        "https://app.example.com,"));
    }

    @Test
    void allowsOnlyExplicitValidChromeExtensionIds() {
        String validExt = "chrome-extension://abcdefghijklmnopabcdefghijklmnop";
        assertEquals(List.of(validExt), SecurityConfig.parseAllowedOrigins(validExt));
        assertThrows(
                IllegalArgumentException.class,
                () -> SecurityConfig.parseAllowedOrigins("chrome-extension://*"));
        assertThrows(
                IllegalArgumentException.class,
                () -> SecurityConfig.parseAllowedOrigins("chrome-extension://short"));
    }
}
