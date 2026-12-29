package com.fraudgpt.backend.agent;

import java.util.concurrent.TimeUnit;

final class AgentMacProcess {

    private AgentMacProcess() {}

    static void run(
            AgentToolContext context,
            int timeoutSeconds,
            String... command) throws Exception {
        if (!System.getProperty("os.name", "").toLowerCase().contains("mac")) {
            throw new IllegalStateException("This tool is available only on macOS");
        }
        Process process = new ProcessBuilder(command).start();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeoutSeconds);
        try {
            while (process.isAlive() && System.nanoTime() < deadline) {
                context.checkCancelled();
                process.waitFor(100, TimeUnit.MILLISECONDS);
            }
            if (process.isAlive()) {
                throw new IllegalStateException("macOS application launch timed out");
            }
            if (process.exitValue() != 0) {
                throw new IllegalStateException("macOS could not complete the requested launch");
            }
        } finally {
            if (process.isAlive()) {
                process.destroyForcibly();
            }
        }
    }
}
