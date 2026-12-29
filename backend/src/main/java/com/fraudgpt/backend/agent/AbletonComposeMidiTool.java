package com.fraudgpt.backend.agent;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Component
@ConditionalOnProperty(
        prefix = "fraudgpt.agent.local-tools",
        name = "enabled",
        havingValue = "true",
        matchIfMissing = true)
public class AbletonComposeMidiTool implements AgentTool {

    private static final int TICKS_PER_BEAT = 480;
    private static final int MAX_NOTES = 64;
    private static final String DESCRIPTION = """
            Create a new MIDI composition and open it in Ableton Live. Arguments must
            be {"title":"short name","tempo":40-200,"notes":[{"pitch":0-127,
            "startBeat":0-63,"durationBeats":0.125-64,"velocity":1-127}]}. Use 1-64
            notes and ensure every note ends by beat 64.
            """;

    @Override
    public AgentToolDefinition definition() {
        return new AgentToolDefinition(
                "ableton.compose_midi",
                DESCRIPTION,
                AgentPermission.SENSITIVE,
                20,
                16 * 1024,
                true);
    }

    @Override
    public void validateArguments(Map<String, Object> arguments) {
        AgentTool.super.validateArguments(arguments);
        if (arguments.size() != 3 || !(arguments.get("title") instanceof String title)
                || title.isBlank() || title.length() > 80) {
            throw new IllegalArgumentException("A short composition title is required");
        }
        int tempo = integer(arguments.get("tempo"), "tempo");
        if (tempo < 40 || tempo > 200) {
            throw new IllegalArgumentException("Tempo must be between 40 and 200 BPM");
        }
        if (!(arguments.get("notes") instanceof List<?> notes)
                || notes.isEmpty() || notes.size() > MAX_NOTES) {
            throw new IllegalArgumentException("A composition must contain 1 to 64 notes");
        }
        for (Object value : notes) {
            if (!(value instanceof Map<?, ?> note) || note.size() != 4) {
                throw new IllegalArgumentException("Each note must have four MIDI fields");
            }
            int pitch = integer(note.get("pitch"), "pitch");
            int velocity = integer(note.get("velocity"), "velocity");
            double startBeat = decimal(note.get("startBeat"), "startBeat");
            double durationBeats = decimal(note.get("durationBeats"), "durationBeats");
            if (pitch < 0 || pitch > 127 || velocity < 1 || velocity > 127
                    || startBeat < 0 || startBeat > 63
                    || durationBeats < 0.125 || durationBeats > 64
                    || startBeat + durationBeats > 64) {
                throw new IllegalArgumentException("A note is outside the MIDI composition limits");
            }
        }
    }

    @Override
    public Map<String, Object> execute(
            Map<String, Object> arguments,
            AgentToolContext context) throws Exception {
        validateArguments(arguments);
        context.checkCancelled();
        if (!System.getProperty("os.name", "").toLowerCase().contains("mac")) {
            throw new IllegalStateException("Ableton control is available only on macOS");
        }

        Path musicDirectory = Path.of(System.getProperty("user.home"), "Music");
        Files.createDirectories(musicDirectory);
        Path musicRoot = musicDirectory.toRealPath();
        Path outputDirectory = musicRoot.resolve("FraudGPT");
        try {
            Files.createDirectory(outputDirectory);
        } catch (FileAlreadyExistsException ignored) {
            if (Files.isSymbolicLink(outputDirectory)
                    || !Files.isDirectory(outputDirectory, LinkOption.NOFOLLOW_LINKS)) {
                throw new IllegalStateException("The MIDI output directory is not a regular directory");
            }
        }
        outputDirectory = outputDirectory.toRealPath();
        if (!outputDirectory.startsWith(musicRoot)) {
            throw new IllegalStateException("The MIDI output directory is outside Music");
        }

        String title = (String) arguments.get("title");
        Path midiFile = outputDirectory.resolve(
                safeFileName(title) + "-" + UUID.randomUUID() + ".mid");
        Path temporaryFile = outputDirectory.resolve(UUID.randomUUID() + ".tmp");
        Process process = null;
        try {
            Files.write(
                    temporaryFile,
                    createMidiFile(arguments),
                    StandardOpenOption.CREATE_NEW,
                    StandardOpenOption.WRITE);
            context.checkCancelled();
            Files.move(temporaryFile, midiFile, StandardCopyOption.ATOMIC_MOVE);
            Path ableton = findAbletonApplication();
            process = new ProcessBuilder(
                    "/usr/bin/open", "-a", ableton.toString(), midiFile.toString())
                    .start();
            long openDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(8);
            while (process.isAlive() && System.nanoTime() < openDeadline) {
                context.checkCancelled();
                process.waitFor(100, TimeUnit.MILLISECONDS);
            }
            if (process.isAlive()) {
                process.destroyForcibly();
                throw new IllegalStateException("Timed out while opening Ableton Live");
            }
            if (process.exitValue() != 0) {
                throw new IllegalStateException("macOS could not open the composition in Ableton Live");
            }
        } catch (Exception exception) {
            if (process != null && process.isAlive()) {
                process.destroyForcibly();
            }
            Files.deleteIfExists(temporaryFile);
            Files.deleteIfExists(midiFile);
            throw exception;
        }

        return Map.of(
                "title", title,
                "tempo", arguments.get("tempo"),
                "noteCount", ((List<?>) arguments.get("notes")).size(),
                "file", midiFile.toString(),
                "openedInAbleton", true);
    }

    static byte[] createMidiFile(Map<String, Object> arguments) {
        int tempo = integer(arguments.get("tempo"), "tempo");
        List<MidiEvent> events = new ArrayList<>();
        events.add(new MidiEvent(0, 0, new byte[] {
                (byte) 0xFF, 0x51, 0x03,
                (byte) ((60_000_000 / tempo) >>> 16),
                (byte) ((60_000_000 / tempo) >>> 8),
                (byte) (60_000_000 / tempo)
        }));
        int lastTick = 0;
        for (Object value : (List<?>) arguments.get("notes")) {
            Map<?, ?> note = (Map<?, ?>) value;
            int pitch = integer(note.get("pitch"), "pitch");
            int velocity = integer(note.get("velocity"), "velocity");
            int startTick = (int) Math.round(
                    decimal(note.get("startBeat"), "startBeat") * TICKS_PER_BEAT);
            int endTick = (int) Math.round(
                    (decimal(note.get("startBeat"), "startBeat")
                            + decimal(note.get("durationBeats"), "durationBeats"))
                            * TICKS_PER_BEAT);
            events.add(new MidiEvent(startTick, 1, new byte[] {
                    (byte) 0x90, (byte) pitch, (byte) velocity
            }));
            events.add(new MidiEvent(endTick, 0, new byte[] {
                    (byte) 0x80, (byte) pitch, 0
            }));
            lastTick = Math.max(lastTick, endTick);
        }
        events.sort(Comparator.comparingInt(MidiEvent::tick)
                .thenComparingInt(MidiEvent::order));

        ByteArrayOutputStream track = new ByteArrayOutputStream();
        int previousTick = 0;
        for (MidiEvent event : events) {
            writeVariableLength(track, event.tick() - previousTick);
            track.writeBytes(event.data());
            previousTick = event.tick();
        }
        writeVariableLength(track, Math.max(0, lastTick - previousTick));
        track.writeBytes(new byte[] {(byte) 0xFF, 0x2F, 0x00});

        ByteArrayOutputStream midi = new ByteArrayOutputStream();
        midi.writeBytes(new byte[] {
                'M', 'T', 'h', 'd', 0, 0, 0, 6, 0, 0, 0, 1,
                (byte) (TICKS_PER_BEAT >>> 8), (byte) TICKS_PER_BEAT
        });
        midi.writeBytes(new byte[] {'M', 'T', 'r', 'k'});
        writeInt(midi, track.size());
        midi.writeBytes(track.toByteArray());
        return midi.toByteArray();
    }

    private static void writeVariableLength(ByteArrayOutputStream output, int value) {
        int buffer = value & 0x7F;
        while ((value >>= 7) > 0) {
            buffer <<= 8;
            buffer |= (value & 0x7F) | 0x80;
        }
        while (true) {
            output.write(buffer & 0xFF);
            if ((buffer & 0x80) == 0) {
                break;
            }
            buffer >>= 8;
        }
    }

    private static void writeInt(ByteArrayOutputStream output, int value) {
        output.write((value >>> 24) & 0xFF);
        output.write((value >>> 16) & 0xFF);
        output.write((value >>> 8) & 0xFF);
        output.write(value & 0xFF);
    }

    private static int integer(Object value, String field) {
        if (!(value instanceof Number number)
                || !Double.isFinite(number.doubleValue())
                || number.doubleValue() != Math.rint(number.doubleValue())
                || number.doubleValue() < Integer.MIN_VALUE
                || number.doubleValue() > Integer.MAX_VALUE) {
            throw new IllegalArgumentException(field + " must be an integer");
        }
        return number.intValue();
    }

    private static double decimal(Object value, String field) {
        if (!(value instanceof Number number) || !Double.isFinite(number.doubleValue())) {
            throw new IllegalArgumentException(field + " must be a number");
        }
        return number.doubleValue();
    }

    private static String safeFileName(String title) {
        String safe = title.toLowerCase().replaceAll("[^a-z0-9._-]+", "-")
                .replaceAll("^-+|-+$", "");
        return safe.isBlank() ? "composition" : safe;
    }

    private static Path findAbletonApplication() {
        for (String application : List.of(
                "/Applications/Ableton Live 12 Suite.app",
                "/Applications/Ableton Live 12.app",
                "/Applications/Ableton Live 11 Suite.app",
                "/Applications/Ableton Live 11.app")) {
            Path path = Path.of(application);
            if (Files.isDirectory(path)) {
                return path;
            }
        }
        throw new IllegalStateException("Ableton Live was not found in /Applications");
    }

    private record MidiEvent(int tick, int order, byte[] data) {}
}
