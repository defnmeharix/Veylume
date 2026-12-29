package com.fraudgpt.backend.agent;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;

final class AgentWorkspace {

    private static final String WORKSPACE_DIRECTORY = "FraudGPT";

    private AgentWorkspace() {}

    static Path root() throws IOException {
        Path documents = Path.of(System.getProperty("user.home"), "Documents");
        Files.createDirectories(documents);
        Path documentsRoot = documents.toRealPath();
        Path workspace = documentsRoot.resolve(WORKSPACE_DIRECTORY);
        try {
            Files.createDirectory(workspace);
        } catch (java.nio.file.FileAlreadyExistsException ignored) {
            if (Files.isSymbolicLink(workspace)
                    || !Files.isDirectory(workspace, LinkOption.NOFOLLOW_LINKS)) {
                throw new IllegalStateException(
                        "The FraudGPT workspace must be a regular directory");
            }
        }
        Path realWorkspace = workspace.toRealPath();
        if (!realWorkspace.startsWith(documentsRoot)) {
            throw new IllegalStateException("The FraudGPT workspace is outside Documents");
        }
        return realWorkspace;
    }

    static String fileName(Object value) {
        if (!(value instanceof String name)
                || !name.matches("[A-Za-z0-9][A-Za-z0-9._ -]{0,79}")
                || name.equals(".") || name.equals("..")) {
            throw new IllegalArgumentException(
                    "File names may contain only letters, numbers, spaces, dots, underscores, and hyphens");
        }
        return name;
    }

    static Path child(Path root, String fileName) throws IOException {
        Path child = root.resolve(fileName).normalize();
        if (!child.getParent().equals(root) || Files.isSymbolicLink(child)) {
            throw new IllegalArgumentException("Only regular files directly inside the workspace are allowed");
        }
        if (Files.exists(child, LinkOption.NOFOLLOW_LINKS)
                && !Files.isRegularFile(child, LinkOption.NOFOLLOW_LINKS)) {
            throw new IllegalArgumentException("Only regular files can be accessed");
        }
        return child;
    }
}
