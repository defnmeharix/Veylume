package com.fraudgpt.backend.agent;

public class AgentToolTimeoutException extends RuntimeException {
    public AgentToolTimeoutException() {
        super("Agent tool execution exceeded its time limit");
    }
}
