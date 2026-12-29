package com.fraudgpt.backend.chat;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

@RestController
@RequestMapping("/api/chats")
public class ChatController {

    private final ConversationService conversationService;
    private final com.fraudgpt.backend.project.ProjectService projectService;

    public ChatController(ConversationService conversationService,
                          com.fraudgpt.backend.project.ProjectService projectService) {
        this.conversationService = conversationService;
        this.projectService = projectService;
    }

    // Create a new conversation
    @PostMapping
    public ResponseEntity<ConversationResponse> createChat(
            Authentication authentication) {

        Conversation conversation =
                conversationService.createConversation(
                        authentication.getName()
                );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ConversationResponse.from(conversation));
    }

    // Retrieve chat history
    @GetMapping
    public ResponseEntity<List<ConversationResponse>> getChats(
            Authentication authentication) {

        List<ConversationResponse> chats =
                conversationService.getUserConversations(
                        authentication.getName()
                );

        return ResponseEntity.ok(chats);
    }

    // Existing non-streaming message endpoint
    @PostMapping("/{conversationId}/messages")
    public ResponseEntity<List<MessageResponse>> sendMessage(
            @PathVariable Long conversationId,
            @Valid @RequestBody CreateMessageRequest request,
            Authentication authentication) {

        List<MessageResponse> responses =
                conversationService.sendMessage(
                        conversationId,
                        authentication.getName(),
                        request.content(),
                        request.attachmentIds()
                );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(responses);
    }

    // New streaming message endpoint
    @PostMapping(
            value = "/{conversationId}/messages/stream",
            produces = MediaType.TEXT_EVENT_STREAM_VALUE
    )
    public SseEmitter streamMessage(
            @PathVariable Long conversationId,
            @Valid @RequestBody CreateMessageRequest request,
            Authentication authentication) {

        return conversationService.streamMessage(
                conversationId,
                authentication.getName(),
                request.content(),
                request.attachmentIds()
        );
    }

    @PutMapping("/{conversationId}/model")
    public ResponseEntity<ConversationResponse> updateModel(
            @PathVariable Long conversationId,
            @RequestBody ModelSelectionRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(conversationService.updateModel(
                conversationId, request.modelName(), authentication.getName()));
    }

    @PutMapping("/{conversationId}/project")
    public ResponseEntity<Void> assignProject(
            @PathVariable Long conversationId,
            @RequestBody ProjectAssignmentRequest request, Authentication authentication) {
        if (request.projectId() == null) {
            throw new IllegalArgumentException("projectId is required");
        }
        projectService.assignConversation(conversationId, request.projectId(), authentication.getName());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{conversationId}/project")
    public ResponseEntity<Void> unassignProject(
            @PathVariable Long conversationId, Authentication authentication) {
        projectService.unassignConversation(conversationId, authentication.getName());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{conversationId}")
    public ResponseEntity<Void> deleteChat(
            @PathVariable Long conversationId, Authentication authentication) {
        conversationService.deleteConversation(conversationId, authentication.getName());
        return ResponseEntity.noContent().build();
    }

    // Retrieve conversation messages
    @GetMapping("/{conversationId}/messages")
    public ResponseEntity<List<MessageResponse>> getMessages(
            @PathVariable Long conversationId,
            Authentication authentication) {

        List<MessageResponse> messages =
                conversationService.getConversationMessages(
                        conversationId,
                        authentication.getName()
                );

        return ResponseEntity.ok(messages);
    }
}