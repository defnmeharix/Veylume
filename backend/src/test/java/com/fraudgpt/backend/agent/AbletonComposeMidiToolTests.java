package com.fraudgpt.backend.agent;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AbletonComposeMidiToolTests {

    private final AbletonComposeMidiTool tool = new AbletonComposeMidiTool();

    @Test
    void acceptsBoundedMidiCompositionAndSerializesStandardMidi() {
        Map<String, Object> arguments = Map.of(
                "title", "Test phrase",
                "tempo", 120,
                "notes", List.of(Map.of(
                        "pitch", 60,
                        "startBeat", 0,
                        "durationBeats", 1,
                        "velocity", 90)));

        assertDoesNotThrow(() -> tool.validateArguments(arguments));
        byte[] midi = AbletonComposeMidiTool.createMidiFile(arguments);

        assertEquals("MThd", new String(midi, 0, 4, StandardCharsets.US_ASCII));
        assertEquals("MTrk", new String(midi, 14, 4, StandardCharsets.US_ASCII));
        assertTrue(contains(midi, new byte[] {(byte) 0x90, 60, 90}));
        assertTrue(contains(midi, new byte[] {(byte) 0x80, 60, 0}));
        assertTrue(contains(midi, new byte[] {(byte) 0xFF, 0x2F, 0}));
    }

    @Test
    void rejectsNotesOutsideTheCompositionBounds() {
        Map<String, Object> arguments = Map.of(
                "title", "Out of range",
                "tempo", 240,
                "notes", List.of(Map.of(
                        "pitch", 200,
                        "startBeat", 63,
                        "durationBeats", 2,
                        "velocity", 0)));

        assertThrows(IllegalArgumentException.class, () -> tool.validateArguments(arguments));
    }

    private boolean contains(byte[] source, byte[] target) {
        for (int start = 0; start <= source.length - target.length; start++) {
            boolean matches = true;
            for (int offset = 0; offset < target.length; offset++) {
                if (source[start + offset] != target[offset]) {
                    matches = false;
                    break;
                }
            }
            if (matches) return true;
        }
        return false;
    }
}
