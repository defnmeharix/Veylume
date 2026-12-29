package com.fraudgpt.backend.agent;

import org.springframework.stereotype.Component;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

import java.net.URI;
import java.util.Locale;
import java.util.Map;

@Component
@ConditionalOnProperty(
        prefix = "fraudgpt.agent.local-tools",
        name = "enabled",
        havingValue = "true",
        matchIfMissing = true)
public class AgentBrowserTool implements AgentTool {

    private static final int MAX_URL_LENGTH = 2048;

    @Override
    public AgentToolDefinition definition() {
        return new AgentToolDefinition(
                "browser.open_url",
                """
                Open an HTTPS URL with a non-local hostname in Safari. Arguments must be
                exactly {"url":"https://..."}. It cannot read pages, click controls, play
                videos, or submit forms.
                """,
                AgentPermission.SENSITIVE,
                10,
                16 * 1024,
                true);
    }

    @Override
    public void validateArguments(Map<String, Object> arguments) {
        AgentTool.super.validateArguments(arguments);
        if (arguments.size() != 1 || !(arguments.get("url") instanceof String url)
                || url.isBlank() || url.length() > MAX_URL_LENGTH) {
            throw new IllegalArgumentException("A valid HTTPS URL is required");
        }
        try {
            URI uri = URI.create(url);
            String host = uri.getHost();
            String normalizedHost = host == null
                    ? ""
                    : host.toLowerCase(Locale.ROOT);
            if (!"https".equalsIgnoreCase(uri.getScheme())
                    || normalizedHost.isBlank()
                    || uri.getRawUserInfo() != null
                    || normalizedHost.startsWith("[")
                    || !normalizedHost.contains(".")
                    || normalizedHost.matches(
                    "(?i)(?:0x[0-9a-f]+|[0-9]+)(?:\\.(?:0x[0-9a-f]+|[0-9]+)){0,3}")
                    || normalizedHost.endsWith(".localhost")
                    || normalizedHost.equals("localhost")
                    || normalizedHost.endsWith(".local")
                    || normalizedHost.endsWith(".internal")
                    || normalizedHost.endsWith(".test")
                    || normalizedHost.endsWith(".")) {
                throw new IllegalArgumentException(
                        "Only HTTPS hostnames outside common local domains are allowed");
            }
        } catch (IllegalArgumentException exception) {
            if (exception.getMessage() != null
                    && exception.getMessage().startsWith("Only HTTPS hostnames")) {
                throw exception;
            }
            throw new IllegalArgumentException("A valid HTTPS URL is required", exception);
        }
    }

    @Override
    public Map<String, Object> execute(
            Map<String, Object> arguments,
            AgentToolContext context) throws Exception {
        validateArguments(arguments);
        context.checkCancelled();
        String url = (String) arguments.get("url");
        AgentMacProcess.run(context, 8, "/usr/bin/open", "-a", "Safari", url);
        return Map.of("url", url, "openedInSafari", true);
    }
}
