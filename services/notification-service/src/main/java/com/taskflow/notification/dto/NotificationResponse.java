package com.taskflow.notification.dto;

import java.time.LocalDateTime;
import java.util.UUID;

public record NotificationResponse(
        UUID id,
        String type,
        UUID taskId,
        String taskName,
        UUID projectId,
        UUID organizationId,
        LocalDateTime createdAt,
        LocalDateTime readAt,
        UUID conversationId,
        UUID senderUserId,
        String message
) {
}
