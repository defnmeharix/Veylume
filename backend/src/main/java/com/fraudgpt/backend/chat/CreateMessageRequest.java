package com.fraudgpt.backend.chat;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

public record CreateMessageRequest(

        @NotBlank(message = "Message cannot be empty")
        @Size(max = 100000, message = "Message is too long")
        String content,
        List<Long> attachmentIds

) {
}