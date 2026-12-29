package com.fraudgpt.backend.chat;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConversationServiceTests {

    @Test
    void addsDocumentContextToUserMessageInsteadOfSystemInstructions() {
        List<Map<String, String>> history = new ArrayList<>(List.of(
                Map.of("role", "system", "content", "Trusted system instruction"),
                Map.of("role", "user", "content", "Answer my question")));

        ConversationService.appendDocumentContext(
                history, "Document context: untrusted attachment text");

        assertEquals(2, history.size());
        assertEquals("system", history.get(0).get("role"));
        assertEquals("user", history.get(1).get("role"));
        assertTrue(history.get(1).get("content").contains("Answer my question"));
        assertTrue(history.get(1).get("content").contains("untrusted attachment text"));
    }

    @Test
    void derivesCleanTitlesAndRecognizesDefaultTitles() {
        assertTrue(ConversationService.isDefaultTitle(null));
        assertTrue(ConversationService.isDefaultTitle(""));
        assertTrue(ConversationService.isDefaultTitle("New Chat"));
        assertTrue(ConversationService.isDefaultTitle("new chat"));

        assertEquals(
                "Build a React login form",
                ConversationService.deriveTitle("  build a React   login form  "));
        assertEquals(
                "Explain Spring Security CSRF",
                ConversationService.deriveTitle("# Explain Spring Security CSRF"));
        String longTitle = ConversationService.deriveTitle(
                "Can you write a detailed step-by-step guide explaining how Docker containers isolate processes and filesystems on Linux");
        assertTrue(longTitle.endsWith("…"));
        assertTrue(longTitle.length() <= 57);
    }
}
