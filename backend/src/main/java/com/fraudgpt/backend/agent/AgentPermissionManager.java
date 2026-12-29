package com.fraudgpt.backend.agent;

import com.fraudgpt.backend.user.User;
import com.fraudgpt.backend.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class AgentPermissionManager {

    private static final Logger log = LoggerFactory.getLogger(AgentPermissionManager.class);

    private final AgentToolRegistry toolRegistry;
    private final AgentToolGrantRepository grantRepository;
    private final UserRepository userRepository;

    public AgentPermissionManager(
            AgentToolRegistry toolRegistry,
            AgentToolGrantRepository grantRepository,
            UserRepository userRepository) {
        this.toolRegistry = toolRegistry;
        this.grantRepository = grantRepository;
        this.userRepository = userRepository;
    }

    public List<AgentToolPermissionResponse> listPermissions(String email) {
        User user = findUser(email);
        Map<String, AgentToolGrant> grants = grantsFor(user.getId());
        return toolRegistry.definitions().stream()
                .map(definition -> toResponse(definition, grants.get(definition.name())))
                .toList();
    }

    public List<AgentToolDefinition> enabledDefinitions(Long userId) {
        Map<String, AgentToolGrant> grants = grantsFor(userId);
        return toolRegistry.definitions().stream()
                .filter(definition -> {
                    AgentToolGrant grant = grants.get(definition.name());
                    return grant != null && grant.isEnabled()
                            && grant.getPermission() == definition.permission();
                })
                .toList();
    }

    public AgentToolPermissionResponse setPermission(
            String email,
            String toolName,
            boolean enabled) {
        User user = findUser(email);
        AgentTool tool = toolRegistry.find(toolName)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Agent tool is not registered"));
        AgentToolDefinition definition = tool.definition();

        AgentToolGrant grant = grantRepository
                .findByUserIdAndToolName(user.getId(), toolName)
                .orElseGet(() -> {
                    AgentToolGrant created = new AgentToolGrant();
                    created.setUser(user);
                    created.setToolName(toolName);
                    return created;
                });
        grant.setPermission(definition.permission());
        grant.setEnabled(enabled);
        AgentToolGrant savedGrant = grantRepository.save(grant);
        log.info("Agent tool permission updated: userId={}, tool={}, permission={}, enabled={}",
                user.getId(), toolName, definition.permission(), enabled);
        return toResponse(definition, savedGrant);
    }

    public AgentPermissionDecision authorize(
            User user,
            AgentToolDefinition tool,
            boolean explicitlyApproved) {
        if (toolRegistry.find(tool.name())
                .filter(registered -> registered.definition().equals(tool))
                .isEmpty()) {
            return AgentPermissionDecision.DENIED;
        }
        AgentToolGrant grant = grantRepository
                .findByUserIdAndToolName(user.getId(), tool.name())
                .orElse(null);
        return decide(
                tool,
                grant == null ? null : grant.getPermission(),
                grant != null && grant.isEnabled(),
                explicitlyApproved);
    }

    static AgentPermissionDecision decide(
            AgentToolDefinition tool,
            AgentPermission grantedPermission,
            boolean enabled,
            boolean explicitlyApproved) {
        if (!enabled || grantedPermission != tool.permission()) {
            return AgentPermissionDecision.DENIED;
        }
        if (tool.requiresApproval() && !explicitlyApproved) {
            return AgentPermissionDecision.APPROVAL_REQUIRED;
        }
        return AgentPermissionDecision.ALLOWED;
    }

    private User findUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "User not found"));
    }

    private Map<String, AgentToolGrant> grantsFor(Long userId) {
        return grantRepository.findAllByUserIdOrderByToolNameAsc(userId)
                .stream()
                .collect(Collectors.toMap(AgentToolGrant::getToolName, Function.identity()));
    }

    private AgentToolPermissionResponse toResponse(
            AgentToolDefinition definition,
            AgentToolGrant grant) {
        boolean enabled = grant != null && grant.isEnabled()
                && grant.getPermission() == definition.permission();
        return new AgentToolPermissionResponse(
                definition.name(),
                definition.description(),
                definition.permission(),
                enabled,
                definition.requiresApproval(),
                definition.maxExecutionSeconds(),
                definition.maxArgumentBytes());
    }
}
