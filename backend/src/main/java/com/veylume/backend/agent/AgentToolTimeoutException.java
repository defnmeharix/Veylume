package com.veylume.backend.agent;

public class AgentToolTimeoutException extends RuntimeException {
    public AgentToolTimeoutException() {
        super("Agent tool execution exceeded its time limit");
    }
}
