package com.fraudgpt.backend.agent;

import java.time.Instant;
import java.util.Objects;
import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;

public record AgentToolContext(
        Instant deadline,
        BooleanSupplier cancellationRequested
) {
    public AgentToolContext {
        Objects.requireNonNull(deadline);
        Objects.requireNonNull(cancellationRequested);
    }

    public void checkCancelled() {
        if (Thread.currentThread().isInterrupted()
                || cancellationRequested.getAsBoolean()) {
            throw new CancellationException("Agent tool execution was cancelled");
        }
        if (!Instant.now().isBefore(deadline)) {
            throw new AgentToolTimeoutException();
        }
    }
}
