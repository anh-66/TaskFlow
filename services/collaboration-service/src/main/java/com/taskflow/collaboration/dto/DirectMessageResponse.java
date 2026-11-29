package com.taskflow.collaboration.dto;

import java.time.LocalDateTime;
import java.util.UUID;

public record DirectMessageResponse(
        UUID id,
        UUID conversationId,
        UUID senderUserId,
        String content,
        LocalDateTime createdAt) {
}
