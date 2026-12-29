package com.fraudgpt.backend.agent;

import org.springframework.stereotype.Component;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

import java.util.Map;
import java.util.Set;

@Component
@ConditionalOnProperty(
        prefix = "fraudgpt.agent.local-tools",
        name = "enabled",
        havingValue = "true",
        matchIfMissing = true)
public class AgentDesktopTool implements AgentTool {

    private static final Set<String> ALLOWED_APPS = Set.of(
            "Ableton Live 12 Suite",
            "Calculator",
            "Safari",
            "TextEdit");

    @Override
    public AgentToolDefinition definition() {
        return new AgentToolDefinition(
                "desktop.open_app",
                """
                Open a supported macOS application. Arguments must be exactly
                {"application":"<app>"} where <app> is one of:
                "Ableton Live 12 Suite", "Calculator", "Safari", or "TextEdit".
                To open a website URL, use browser.open_url instead of opening Safari.
                To compose MIDI in Ableton, use ableton.compose_midi directly (it opens Ableton itself).
                """,
                AgentPermission.SENSITIVE,
                10,
                256,
                true);
    }

    @Override
    public void validateArguments(Map<String, Object> arguments) {
        AgentTool.super.validateArguments(arguments);
        if (arguments.size() != 1
                || !(arguments.get("application") instanceof String application)
                || !ALLOWED_APPS.contains(application)) {
            throw new IllegalArgumentException("Application is not in the supported app list");
        }
    }

    @Override
    public Map<String, Object> execute(
            Map<String, Object> arguments,
            AgentToolContext context) throws Exception {
        validateArguments(arguments);
        context.checkCancelled();
        String application = (String) arguments.get("application");
        AgentMacProcess.run(context, 8, "/usr/bin/open", "-a", application);
        return Map.of("application", application, "opened", true);
    }
}
