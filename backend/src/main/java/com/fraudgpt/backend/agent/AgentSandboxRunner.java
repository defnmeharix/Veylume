package com.fraudgpt.backend.agent;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Component
public class AgentSandboxRunner {

    private static final long MAX_OUTPUT_BYTES = 16 * 1024;
    private static final String WORKSPACE_TARGET = "/workspace";

    private final String dockerCommand;
    private final String image;

    public AgentSandboxRunner(
            @Value("${fraudgpt.agent.sandbox.docker-command:docker}") String dockerCommand,
            @Value("${fraudgpt.agent.sandbox.image:fraudgpt-agent-sandbox:1}") String image) {
        if (dockerCommand == null || !dockerCommand.matches("[A-Za-z0-9_./-]{1,256}")) {
            throw new IllegalArgumentException("Invalid Docker command path");
        }
        if (image == null || !image.matches("[A-Za-z0-9][A-Za-z0-9._/:@-]{0,255}")) {
            throw new IllegalArgumentException("Invalid agent sandbox image reference");
        }
        this.dockerCommand = dockerCommand;
        this.image = image;
    }

    public SandboxRuntimeStatus checkRuntimeStatus() {
        AgentToolContext context = new AgentToolContext(
                java.time.Instant.now().plusSeconds(4), () -> false);
        final String dockerContext;
        try {
            dockerContext = localDockerContext(context);
        } catch (Exception exception) {
            if (exception instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            return new SandboxRuntimeStatus(false, false);
        }
        Path outputFile = null;
        Process process = null;
        try {
            outputFile = Files.createTempFile("fraudgpt-docker-inspect-", ".log");
            ProcessBuilder processBuilder = new ProcessBuilder(
                    dockerCommand,
                    "--context=" + dockerContext,
                    "image",
                    "inspect",
                    image)
                    .redirectErrorStream(true)
                    .redirectOutput(outputFile.toFile());
            processBuilder.environment().keySet().removeIf(key -> key.startsWith("DOCKER_"));
            process = processBuilder.start();
            long deadline = System.nanoTime() + Duration.ofSeconds(3).toNanos();
            while (process.isAlive() && System.nanoTime() < deadline) {
                if (Files.size(outputFile) > MAX_OUTPUT_BYTES) {
                    return new SandboxRuntimeStatus(true, false);
                }
                process.waitFor(50, TimeUnit.MILLISECONDS);
            }
            if (process.isAlive()) {
                return new SandboxRuntimeStatus(true, false);
            }
            if (process.exitValue() == 0) {
                return new SandboxRuntimeStatus(true, true);
            }
            String output = Files.readString(outputFile, StandardCharsets.UTF_8);
            boolean daemonUnavailable = output.contains("Cannot connect to the Docker daemon")
                    || output.contains("Is the docker daemon running")
                    || output.contains("failed to connect to the docker API")
                    || output.contains("connect: no such file or directory");
            return new SandboxRuntimeStatus(!daemonUnavailable, false);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return new SandboxRuntimeStatus(true, false);
        } catch (IOException exception) {
            return new SandboxRuntimeStatus(false, false);
        } finally {
            if (process != null && process.isAlive()) {
                process.destroyForcibly();
            }
            if (outputFile != null) {
                try {
                    Files.deleteIfExists(outputFile);
                } catch (IOException ignored) {
                }
            }
        }
    }

    public record SandboxRuntimeStatus(boolean dockerAvailable, boolean sandboxImageAvailable) {}

    public String run(
            Path workspace,
            String command,
            AgentToolContext context) throws Exception {
        Path realWorkspace = workspace.toRealPath();
        if (!Files.isDirectory(realWorkspace) || realWorkspace.toString().contains(",")) {
            throw new IllegalArgumentException("The sandbox workspace path is not supported");
        }
        Path temporaryDirectory = Files.createTempDirectory("fraudgpt-agent-sandbox-");
        Path outputFile = temporaryDirectory.resolve("output.log");
        Path containerIdFile = temporaryDirectory.resolve("container-id");
        Process process = null;
        String dockerContext = null;
        try {
            Files.createFile(outputFile);
            dockerContext = localDockerContext(context);
            List<String> dockerArgs = commandArguments(
                    realWorkspace, command, containerIdFile, dockerContext);
            ProcessBuilder processBuilder = new ProcessBuilder(dockerArgs)
                    .redirectErrorStream(true)
                    .redirectOutput(outputFile.toFile());
            processBuilder.environment().keySet().removeIf(key -> key.startsWith("DOCKER_"));
            process = processBuilder.start();
            long deadline = System.nanoTime() + Duration.ofSeconds(12).toNanos();
            while (process.isAlive() && System.nanoTime() < deadline) {
                context.checkCancelled();
                if (Files.size(outputFile) > MAX_OUTPUT_BYTES) {
                    throw new IllegalStateException("Sandbox output exceeded 16 KiB");
                }
                process.waitFor(100, TimeUnit.MILLISECONDS);
            }
            if (process.isAlive()) {
                throw new IllegalStateException("Sandbox execution timed out");
            }
            long outputSize = Files.size(outputFile);
            if (outputSize > MAX_OUTPUT_BYTES) {
                throw new IllegalStateException("Sandbox output exceeded 16 KiB");
            }
            String output = Files.readString(outputFile, StandardCharsets.UTF_8);
            if (process.exitValue() != 0) {
                if (output.contains("No such image")) {
                    throw new IllegalStateException(
                            "Agent sandbox image is missing; build backend/sandbox/Dockerfile first");
                }
                if (output.contains("Is the docker daemon running")
                        || output.contains("Cannot connect to the Docker daemon")) {
                    throw new IllegalStateException("Docker is unavailable; sandbox execution was blocked");
                }
                throw new IllegalStateException(
                        output.isBlank() ? "Sandbox execution failed" : truncate(output.trim()));
            }
            return output;
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Docker could not be started; sandbox execution was blocked", exception);
        } finally {
            if (process != null && process.isAlive()) {
                try {
                    terminateContainer(containerIdFile, dockerContext);
                } finally {
                    process.destroyForcibly();
                }
            }
            Files.deleteIfExists(containerIdFile);
            Files.deleteIfExists(outputFile);
            Files.deleteIfExists(temporaryDirectory);
        }
    }

    List<String> commandArguments(Path workspace, String command) {
        return commandArguments(
                workspace,
                command,
                Path.of("/tmp/fraudgpt-agent-container-id"),
                "local-context");
    }

    private List<String> commandArguments(
            Path workspace,
            String command,
            Path containerIdFile,
            String dockerContext) {
        List<String> args = new ArrayList<>(List.of(
                dockerCommand,
                "--context=" + dockerContext,
                "run",
                "--rm",
                "--pull=never",
                "--cidfile=" + containerIdFile,
                "--network=none",
                "--read-only",
                "--cap-drop=ALL",
                "--security-opt=no-new-privileges:true",
                "--pids-limit=32",
                "--memory=128m",
                "--cpus=0.5",
                "--user=10001:10001",
                "--workdir=" + WORKSPACE_TARGET,
                "--mount=type=bind,source=" + workspace
                        + ",target=" + WORKSPACE_TARGET + ",readonly",
                "--tmpfs=/tmp:rw,noexec,nosuid,nodev,size=16m,mode=1777",
                "--entrypoint=" + executable(command)));
        if ("git_status".equals(command)) {
            args.addAll(List.of(
                    "--env=GIT_CONFIG_NOSYSTEM=1",
                    "--env=GIT_CONFIG_GLOBAL=/dev/null",
                    "--env=GIT_OPTIONAL_LOCKS=0",
                    "--env=GIT_TERMINAL_PROMPT=0",
                    "--env=HOME=/tmp"));
        }
        args.add(image);
        args.addAll(commandArguments(command));
        return List.copyOf(args);
    }

    private String localDockerContext(AgentToolContext context) throws Exception {
        String contextName = runDockerMetadataCommand(
                List.of(dockerCommand, "context", "show"), context).trim();
        if (!contextName.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,63}")) {
            throw new IllegalStateException("Docker returned an invalid context name");
        }
        String endpoint = runDockerMetadataCommand(
                List.of(
                        dockerCommand,
                        "context",
                        "inspect",
                        "--format={{json .Endpoints.docker.Host}}",
                        contextName),
                context).trim();
        if (endpoint.startsWith("\"") && endpoint.endsWith("\"") && endpoint.length() >= 2) {
            endpoint = endpoint.substring(1, endpoint.length() - 1);
        }
        if (!endpoint.startsWith("unix://")) {
            throw new IllegalStateException(
                    "Only a local Docker Unix-socket context is allowed for agent sandboxing");
        }
        return contextName;
    }

    private String runDockerMetadataCommand(
            List<String> command,
            AgentToolContext context) throws Exception {
        Path outputFile = Files.createTempFile("fraudgpt-docker-context-", ".log");
        Process process = null;
        try {
            ProcessBuilder processBuilder = new ProcessBuilder(command)
                    .redirectErrorStream(true)
                    .redirectOutput(outputFile.toFile());
            processBuilder.environment().keySet().removeIf(key -> key.startsWith("DOCKER_"));
            process = processBuilder.start();
            long deadline = System.nanoTime() + Duration.ofSeconds(1).toNanos();
            while (process.isAlive() && System.nanoTime() < deadline) {
                context.checkCancelled();
                if (Files.size(outputFile) > 4096) {
                    throw new IllegalStateException("Docker context metadata exceeded the allowed size");
                }
                process.waitFor(50, TimeUnit.MILLISECONDS);
            }
            if (process.isAlive()) {
                throw new IllegalStateException("Docker context validation timed out");
            }
            String output = Files.readString(outputFile, StandardCharsets.UTF_8);
            if (process.exitValue() != 0) {
                throw new IllegalStateException(
                        output.isBlank() ? "Docker context validation failed" : truncate(output.trim()));
            }
            return output;
        } finally {
            if (process != null && process.isAlive()) {
                process.destroyForcibly();
            }
            Files.deleteIfExists(outputFile);
        }
    }

    private String executable(String command) {
        return switch (command) {
            case "list_files" -> "/bin/ls";
            case "git_status" -> "/usr/bin/git";
            default -> throw new IllegalArgumentException("Unsupported sandbox command");
        };
    }

    private List<String> commandArguments(String command) {
        return switch (command) {
            case "list_files" -> List.of("-1", WORKSPACE_TARGET);
            case "git_status" -> List.of(
                    "-c", "core.fsmonitor=false",
                    "-c", "core.hooksPath=/dev/null",
                    "-c", "safe.directory=/workspace",
                    "--no-optional-locks",
                    "-C", WORKSPACE_TARGET,
                    "status", "--short", "--untracked-files=no");
            default -> throw new IllegalArgumentException("Unsupported sandbox command");
        };
    }

    private String truncate(String value) {
        return value.length() > 1000 ? value.substring(0, 1000) : value;
    }

    private void terminateContainer(Path containerIdFile, String dockerContext) {
        boolean interrupted = Thread.interrupted();
        Process cleanup = null;
        try {
            if (!Files.isRegularFile(containerIdFile)) {
                return;
            }
            String containerId = Files.readString(containerIdFile, StandardCharsets.UTF_8).trim();
            if (!containerId.matches("[a-f0-9]{12,64}")) {
                return;
            }
            cleanup = new ProcessBuilder(
                    dockerCommand,
                    "--context=" + dockerContext,
                    "rm",
                    "--force",
                    containerId)
                    .redirectErrorStream(true)
                    .start();
            if (!cleanup.waitFor(2, TimeUnit.SECONDS)) {
                cleanup.destroyForcibly();
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Could not clean up the interrupted sandbox container", exception);
        } catch (InterruptedException exception) {
            interrupted = true;
        } finally {
            if (cleanup != null && cleanup.isAlive()) {
                cleanup.destroyForcibly();
            }
            if (interrupted) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
