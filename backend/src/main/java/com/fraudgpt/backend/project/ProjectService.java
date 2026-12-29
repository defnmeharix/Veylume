package com.fraudgpt.backend.project;

import com.fraudgpt.backend.chat.Conversation;
import com.fraudgpt.backend.chat.ConversationRepository;
import com.fraudgpt.backend.ai.OllamaService;
import com.fraudgpt.backend.user.User;
import com.fraudgpt.backend.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
public class ProjectService {
    private final ProjectRepository projectRepository;
    private final ConversationRepository conversationRepository;
    private final UserRepository userRepository;
    private final OllamaService ollamaService;

    public ProjectService(ProjectRepository projectRepository, ConversationRepository conversationRepository, UserRepository userRepository, OllamaService ollamaService) {
        this.projectRepository = projectRepository;
        this.conversationRepository = conversationRepository;
        this.userRepository = userRepository;
        this.ollamaService = ollamaService;
    }

    private User requireUser(String email) {
        return userRepository.findByEmail(email).orElseThrow(() -> new IllegalArgumentException("User not found"));
    }

    @Transactional(readOnly = true)
    public List<ProjectResponse> list(String email) {
        User user = requireUser(email);
        return projectRepository.findAllByUserIdOrderByUpdatedAtDesc(user.getId()).stream().map(ProjectResponse::from).toList();
    }

    @Transactional
    public ProjectResponse create(String email, String name) {
        User user = requireUser(email);
        Project project = new Project();
        project.setName(name.trim());
        project.setUser(user);
        return ProjectResponse.from(projectRepository.save(project));
    }

    @Transactional
    public ProjectResponse rename(Long projectId, String email, String name) {
        User user = requireUser(email);
        Project project = projectRepository.findByIdAndUserId(projectId, user.getId())
                .orElseThrow(() -> new IllegalArgumentException("Project not found"));
        project.setName(name.trim());
        return ProjectResponse.from(project);
    }

    @Transactional
    public void delete(Long projectId, String email) {
        User user = requireUser(email);
        Project project = projectRepository.findByIdAndUserId(projectId, user.getId())
                .orElseThrow(() -> new IllegalArgumentException("Project not found"));
        conversationRepository.unassignProject(projectId, user.getId());
        projectRepository.delete(project);
    }

    @Transactional(readOnly = true)
    public List<com.fraudgpt.backend.chat.ConversationResponse> conversations(Long projectId, String email) {
        User user = requireUser(email);
        if (!projectRepository.existsByIdAndUserId(projectId, user.getId())) {
            throw new IllegalArgumentException("Project not found");
        }
        return conversationRepository.findAllByProjectIdAndUserIdOrderByUpdatedAtDesc(projectId, user.getId())
                .stream().map(com.fraudgpt.backend.chat.ConversationResponse::from).toList();
    }

    @Transactional
    public Conversation createConversation(Long projectId, String email) {
        User user = requireUser(email);
        Project project = projectRepository.findByIdAndUserId(projectId, user.getId())
                .orElseThrow(() -> new IllegalArgumentException("Project not found"));
        Conversation conversation = new Conversation();
        conversation.setTitle("New Chat");
        conversation.setUser(user);
        conversation.setModelName(user.getDefaultModel() != null
                && !user.getDefaultModel().isBlank()
                && ollamaService.isModelAvailable(user.getDefaultModel())
                ? user.getDefaultModel()
                : ollamaService.getDefaultModel());
        conversation.setProject(project);
        return conversationRepository.save(conversation);
    }

    @Transactional
    public void assignConversation(Long conversationId, Long projectId, String email) {
        User user = requireUser(email);
        Conversation conversation = conversationRepository.findByIdAndUserId(conversationId, user.getId())
                .orElseThrow(() -> new IllegalArgumentException("Conversation not found"));
        Project project = projectRepository.findByIdAndUserId(projectId, user.getId())
                .orElseThrow(() -> new IllegalArgumentException("Project not found"));
        conversation.setProject(project);
    }

    @Transactional
    public void unassignConversation(Long conversationId, String email) {
        User user = requireUser(email);
        Conversation conversation = conversationRepository.findByIdAndUserId(conversationId, user.getId())
                .orElseThrow(() -> new IllegalArgumentException("Conversation not found"));
        conversation.setProject(null);
    }
}
