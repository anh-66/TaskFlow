package com.taskflow.collaboration.dto;

import java.time.LocalDateTime;
import java.util.UUID;

public record DirectConversationResponse(
        UUID id,
        UUID otherUserId,
        LocalDateTime createdAt) {
}
