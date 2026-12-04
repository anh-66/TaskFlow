package com.taskflow.project.dto;

import java.util.UUID;

public record NotificationEventRequest(
        UUID recipientUserId,
        String type,
        UUID taskId,
        String taskName,
        UUID projectId,
        UUID organizationId,
        UUID senderUserId,
        String message
) {
}
