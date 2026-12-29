package com.fraudgpt.backend.chat;

import com.fraudgpt.backend.ai.OllamaService;
import com.fraudgpt.backend.document.DocumentAttachmentService;
import com.fraudgpt.backend.user.User;
import com.fraudgpt.backend.user.UserRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

@Service
public class ConversationService {

        private static final Logger log =
        LoggerFactory.getLogger(ConversationService.class);

    private final ConversationRepository conversationRepository;
    private final UserRepository userRepository;
    private final MessageRepository messageRepository;
    private final OllamaService ollamaService;
    private final DocumentAttachmentService documentAttachmentService;

    public ConversationService(
            ConversationRepository conversationRepository,
            UserRepository userRepository,
            MessageRepository messageRepository,
            OllamaService ollamaService,
            DocumentAttachmentService documentAttachmentService) {

        this.conversationRepository = conversationRepository;
        this.userRepository = userRepository;
        this.messageRepository = messageRepository;
        this.ollamaService = ollamaService;
        this.documentAttachmentService = documentAttachmentService;
    }

    // Create a new conversation
    @Transactional
    public Conversation createConversation(String email) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException("User not found"));

        Conversation conversation = new Conversation();
        conversation.setTitle("New Chat");
        conversation.setUser(user);
        conversation.setModelName(modelPreference(user));

        return conversationRepository.save(conversation);
    }

    // Retrieve user's conversations
    @Transactional(readOnly = true)
    public List<ConversationResponse> getUserConversations(String email) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException("User not found"));

        return conversationRepository
                .findAllByUserIdOrderByUpdatedAtDesc(user.getId())
                .stream()
                .map(ConversationResponse::from)
                .toList();
    }

    // Existing non-streaming message method
    @Transactional
    public List<MessageResponse> sendMessage(
            Long conversationId,
            String email,
            String content) {
        return sendMessage(conversationId, email, content, List.of());
    }

    @Transactional
    public List<MessageResponse> sendMessage(
            Long conversationId,
            String email,
            String content,
            List<Long> attachmentIds) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException("User not found"));

        Conversation conversation = conversationRepository
                .findByIdAndUserId(conversationId, user.getId())
                .orElseThrow(() ->
                        new IllegalArgumentException("Conversation not found"));

        Message userMessage = new Message();
        userMessage.setConversation(conversation);
        userMessage.setRole(Message.Role.USER);
        userMessage.setContent(content);

        messageRepository.save(userMessage);
        applyInitialTitle(conversation, content);

        List<Message> previousMessages =
                messageRepository
                        .findAllByConversationIdOrderByCreatedAtAsc(conversationId);

        List<Map<String, String>> history = new ArrayList<>();

        for (Message message : previousMessages) {

            String role = message.getRole() == Message.Role.ASSISTANT
                    ? "assistant"
                    : "user";

            history.add(Map.of(
                    "role", role,
                    "content", message.getContent()
            ));
        }
        addDocumentContext(history, conversation, user, attachmentIds);

        String aiContent = ollamaService.generateResponse(history, modelFor(conversation));

        Message aiMessage = new Message();
        aiMessage.setConversation(conversation);
        aiMessage.setRole(Message.Role.ASSISTANT);
        aiMessage.setContent(aiContent);

        messageRepository.save(aiMessage);

        conversation.touch();

        return List.of(
                MessageResponse.from(userMessage),
                MessageResponse.from(aiMessage)
        );
    }

    // New streaming message method
    public SseEmitter streamMessage(
            Long conversationId,
            String email,
            String content) {
        return streamMessage(conversationId, email, content, List.of());
    }

    public SseEmitter streamMessage(
            Long conversationId,
            String email,
            String content,
            List<Long> attachmentIds) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException("User not found"));

        Conversation conversation = conversationRepository
                .findByIdAndUserId(conversationId, user.getId())
                .orElseThrow(() ->
                        new IllegalArgumentException("Conversation not found"));

        // Save the user's message
        Message userMessage = new Message();
        userMessage.setConversation(conversation);
        userMessage.setRole(Message.Role.USER);
        userMessage.setContent(content);

        messageRepository.save(userMessage);
        if (applyInitialTitle(conversation, content)) {
            conversation.touch();
            conversationRepository.save(conversation);
        }

        // Load conversation history
        List<Message> previousMessages =
                messageRepository
                        .findAllByConversationIdOrderByCreatedAtAsc(conversationId);

        List<Map<String, String>> history = new ArrayList<>();

        for (Message message : previousMessages) {

            String role;

            if (message.getRole() == Message.Role.ASSISTANT) {
                role = "assistant";
            } else if (message.getRole() == Message.Role.SYSTEM) {
                role = "system";
            } else {
                role = "user";
            }

            history.add(Map.of(
                    "role", role,
                    "content", message.getContent()
            ));
        }
        addDocumentContext(history, conversation, user, attachmentIds);

        Long userId = user.getId();
        String selectedModel = modelFor(conversation);

        SseEmitter emitter = new SseEmitter(300000L);

        // Generate the response asynchronously
        CompletableFuture.runAsync(() -> {

            StringBuilder completeResponse = new StringBuilder();

            try {

                ollamaService.streamResponse(history, selectedModel, token -> {

                    completeResponse.append(token);

                    try {
                        if (completeResponse.length() == token.length()) {

    log.info(
            "[TIMING] Sending first SSE token to frontend: {}",
            java.time.Instant.now()
    );
}

emitter.send(
        SseEmitter.event()
                .name("token")
                .data(token)
);

if (completeResponse.length() == token.length()) {

    log.info(
            "[TIMING] First SSE token sent successfully: {}",
            java.time.Instant.now()
    );
}
                    } catch (IOException exception) {
                        throw new RuntimeException(exception);
                    }
                });

                // Save the completed AI response
                Conversation updatedConversation =
                        conversationRepository
                                .findByIdAndUserId(conversationId, userId)
                                .orElseThrow(() ->
                                        new IllegalArgumentException(
                                                "Conversation not found"));

                Message aiMessage = new Message();
                aiMessage.setConversation(updatedConversation);
                aiMessage.setRole(Message.Role.ASSISTANT);
                aiMessage.setContent(completeResponse.toString());

                messageRepository.save(aiMessage);

                updatedConversation.touch();
                conversationRepository.save(updatedConversation);

                // Notify frontend that generation is complete
                emitter.send(
                        SseEmitter.event()
                                .name("done")
                                .data(MessageResponse.from(aiMessage))
                );

                emitter.complete();

            } catch (Exception exception) {

                log.error("Streaming AI generation failed for conversation {}", conversationId, exception);

                try {
                    emitter.send(
                            SseEmitter.event()
                                    .name("error")
                                    .data("AI generation failed. Please check Ollama availability and try again.")
                    );
                } catch (IOException ignored) {
                    // Client may already have disconnected
                }

                emitter.completeWithError(exception);
            }

        });

        return emitter;
    }


    private String modelFor(Conversation conversation) {
        return conversation.getModelName() == null || conversation.getModelName().isBlank()
                ? ollamaService.getDefaultModel() : conversation.getModelName();
    }

    private String modelPreference(User user) {
        if (user.getDefaultModel() != null
                && !user.getDefaultModel().isBlank()
                && ollamaService.isModelAvailable(user.getDefaultModel())) {
            return user.getDefaultModel();
        }
        return ollamaService.getDefaultModel();
    }

    @Transactional
    public ConversationResponse updateModel(Long conversationId, String model, String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        Conversation conversation = conversationRepository.findByIdAndUserId(conversationId, user.getId())
                .orElseThrow(() -> new IllegalArgumentException("Conversation not found"));
        if (!ollamaService.isModelAvailable(model)) {
            throw new IllegalArgumentException("Model is not installed or available in Ollama: " + model);
        }
        conversation.setModelName(model);
        conversation.touch();
        return ConversationResponse.from(conversationRepository.save(conversation));
    }

    // Retrieve conversation messages
    @Transactional(readOnly = true)
    public List<MessageResponse> getConversationMessages(
            Long conversationId,
            String email) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException("User not found"));

        conversationRepository
                .findByIdAndUserId(conversationId, user.getId())
                .orElseThrow(() ->
                        new IllegalArgumentException("Conversation not found"));

        return messageRepository
                .findAllByConversationIdOrderByCreatedAtAsc(conversationId)
                .stream()
                .map(MessageResponse::from)
                .toList();
    }

    // Delete a conversation and its messages, restricted to its owner.
    @Transactional
    public void deleteConversation(Long conversationId, String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        Conversation conversation = conversationRepository.findByIdAndUserId(conversationId, user.getId())
                .orElseThrow(() -> new IllegalArgumentException("Conversation not found"));
        documentAttachmentService.deleteConversationAttachments(conversationId);
        messageRepository.deleteAllByConversationId(conversationId);
        conversationRepository.delete(conversation);
    }

    private void addDocumentContext(
            List<Map<String, String>> history,
            Conversation conversation,
            User user,
            List<Long> attachmentIds) {
        String context = documentAttachmentService.buildDocumentContext(
                conversation.getId(), user.getId(), attachmentIds);
        appendDocumentContext(history, context);
    }

    static boolean isDefaultTitle(String title) {
        return title == null || title.isBlank() || "new chat".equalsIgnoreCase(title.trim());
    }

    static String deriveTitle(String content) {
        if (content == null) {
            return "New Chat";
        }
        String cleaned = content
                .replaceAll("\\r?\\n+", " ")
                .replaceAll("\\s+", " ")
                .replaceAll("^[#>*_`\"'\\s-]+", "")
                .replaceAll("[\"'`]+$", "")
                .trim();
        if (cleaned.isEmpty()) {
            return "New Chat";
        }
        String capitalized = Character.toUpperCase(cleaned.charAt(0)) + cleaned.substring(1);
        int maxLength = 56;
        if (capitalized.length() <= maxLength) {
            return capitalized;
        }
        int lastSpace = capitalized.lastIndexOf(' ', maxLength);
        if (lastSpace >= 20) {
            return capitalized.substring(0, lastSpace).trim() + "…";
        }
        return capitalized.substring(0, maxLength).trim() + "…";
    }

    private boolean applyInitialTitle(Conversation conversation, String content) {
        if (!isDefaultTitle(conversation.getTitle())) {
            return false;
        }
        String title = deriveTitle(content);
        if (isDefaultTitle(title)) {
            return false;
        }
        conversation.setTitle(title);
        return true;
    }

    static void appendDocumentContext(
            List<Map<String, String>> history,
            String context) {
        if (context == null || context.isBlank()) {
            return;
        }
        for (int index = history.size() - 1; index >= 0; index--) {
            Map<String, String> message = history.get(index);
            if ("user".equals(message.get("role"))) {
                history.set(index, Map.of(
                        "role", "user",
                        "content", message.get("content") + "\n\n" + context));
                return;
            }
        }
        history.add(Map.of("role", "user", "content", context));
    }
}
