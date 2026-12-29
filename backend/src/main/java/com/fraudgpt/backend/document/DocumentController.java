package com.fraudgpt.backend.document;

import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/documents")
public class DocumentController {

    private final DocumentAttachmentService documentService;

    public DocumentController(DocumentAttachmentService documentService) {
        this.documentService = documentService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DocumentAttachmentResponse> upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "conversationId", required = false) Long conversationId,
            Authentication authentication) throws IOException {
        return ResponseEntity.status(201).body(documentService.upload(
                file, conversationId, authentication.getName()));
    }

    @GetMapping
    public ResponseEntity<List<DocumentAttachmentResponse>> list(
            Authentication authentication) {
        return ResponseEntity.ok(documentService.list(authentication.getName()));
    }

    @GetMapping("/conversation/{conversationId}")
    public ResponseEntity<List<DocumentAttachmentResponse>> listForConversation(
            @PathVariable Long conversationId,
            Authentication authentication) {
        return ResponseEntity.ok(documentService.listForConversation(
                conversationId, authentication.getName()));
    }

    @GetMapping("/{attachmentId}/download")
    public ResponseEntity<Resource> download(
            @PathVariable Long attachmentId,
            Authentication authentication) throws IOException {
        DocumentAttachmentResponse metadata = documentService.list(
                        authentication.getName()).stream()
                .filter(item -> item.id().equals(attachmentId))
                .findFirst()
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.NOT_FOUND,
                        "Document attachment not found"));
        Resource resource = documentService.download(
                attachmentId, authentication.getName());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename(metadata.name()).build());
        headers.setContentType(MediaType.parseMediaType(metadata.mediaType()));
        headers.set("X-Content-Type-Options", "nosniff");
        return ResponseEntity.ok().headers(headers).body(resource);
    }

    @DeleteMapping("/{attachmentId}")
    public ResponseEntity<Void> delete(
            @PathVariable Long attachmentId,
            Authentication authentication) throws IOException {
        documentService.delete(attachmentId, authentication.getName());
        return ResponseEntity.noContent().build();
    }
}
