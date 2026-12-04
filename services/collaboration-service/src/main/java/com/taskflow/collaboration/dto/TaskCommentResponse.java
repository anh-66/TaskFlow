package com.taskflow.collaboration.dto;

import java.time.LocalDateTime;
import java.util.UUID;

public record TaskCommentResponse(
        UUID id,
        UUID taskId,
        UUID parentCommentId,
        UUID authorUserId,
        String content,
        boolean edited,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
