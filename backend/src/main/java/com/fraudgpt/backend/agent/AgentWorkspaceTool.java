package com.fraudgpt.backend.agent;

import org.springframework.stereotype.Component;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

@Component
@ConditionalOnProperty(
        prefix = "fraudgpt.agent.local-tools",
        name = "enabled",
        havingValue = "true",
        matchIfMissing = true)
public class AgentWorkspaceTool implements AgentTool {

    private static final int MAX_READ_BYTES = 8 * 1024;
    private static final int MAX_WRITE_BYTES = 8 * 1024;
    private static final String DESCRIPTION = """
            Access the dedicated ~/Documents/FraudGPT workspace only. Arguments:
            {"action":"list"}; {"action":"read","fileName":"name.txt"}; or
            {"action":"create","fileName":"name.txt","content":"text"}.
            Reads and creation are limited to 8 KiB; creation never overwrites.
            """;

    @Override
    public AgentToolDefinition definition() {
        return new AgentToolDefinition(
                "filesystem.workspace",
                DESCRIPTION,
                AgentPermission.SENSITIVE,
                5,
                16 * 1024,
                true);
    }

    @Override
    public void validateArguments(Map<String, Object> arguments) {
        AgentTool.super.validateArguments(arguments);
        Object action = arguments.get("action");
        if ("list".equals(action)) {
            requireKeys(arguments, "action");
        } else if ("read".equals(action)) {
            requireKeys(arguments, "action", "fileName");
            AgentWorkspace.fileName(arguments.get("fileName"));
        } else if ("create".equals(action)) {
            requireKeys(arguments, "action", "fileName", "content");
            AgentWorkspace.fileName(arguments.get("fileName"));
            if (!(arguments.get("content") instanceof String content)
                    || content.getBytes(StandardCharsets.UTF_8).length > MAX_WRITE_BYTES) {
                throw new IllegalArgumentException("File content must be text no larger than 8 KiB");
            }
        } else {
            throw new IllegalArgumentException("Action must be list, read, or create");
        }
    }

    @Override
    public Map<String, Object> execute(
            Map<String, Object> arguments,
            AgentToolContext context) throws Exception {
        validateArguments(arguments);
        context.checkCancelled();
        Path root = AgentWorkspace.root();
        String action = (String) arguments.get("action");
        if ("list".equals(action)) {
            List<String> listedFiles;
            try (var entries = Files.list(root)) {
                listedFiles = entries
                        .filter(path -> !Files.isSymbolicLink(path))
                        .filter(path -> Files.isRegularFile(path))
                        .map(path -> path.getFileName().toString())
                        .filter(name -> name.matches("[A-Za-z0-9][A-Za-z0-9._ -]{0,79}"))
                        .sorted(Comparator.naturalOrder())
                        .limit(501)
                        .toList();
            }
            return Map.of(
                    "directory", root.toString(),
                    "files", listedFiles.stream().limit(500).toList(),
                    "truncated", listedFiles.size() > 500);
        }
        Path file = AgentWorkspace.child(
                root, AgentWorkspace.fileName(arguments.get("fileName")));
        if ("read".equals(action)) {
            if (!Files.exists(file) || !Files.isRegularFile(file)) {
                throw new IllegalArgumentException("The requested workspace file does not exist");
            }
            byte[] content;
            try (var input = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
                content = input.readNBytes(MAX_READ_BYTES + 1);
            }
            if (content.length > MAX_READ_BYTES) {
                throw new IllegalArgumentException("Workspace files larger than 8 KiB cannot be read");
            }
            return Map.of(
                    "fileName", file.getFileName().toString(),
                    "content", new String(content, StandardCharsets.UTF_8));
        }

        context.checkCancelled();
        Files.writeString(
                file,
                (String) arguments.get("content"),
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE_NEW,
                StandardOpenOption.WRITE);
        return Map.of(
                "fileName", file.getFileName().toString(),
                "created", true,
                "bytes", Files.size(file));
    }

    private static void requireKeys(Map<String, Object> arguments, String... keys) {
        if (arguments.size() != keys.length
                || !arguments.keySet().containsAll(List.of(keys))) {
            throw new IllegalArgumentException("Arguments do not match the selected workspace action");
        }
    }
}
