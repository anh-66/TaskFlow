package com.taskflow.task.dto;

import java.util.UUID;

public record TaskAssignedNotificationRequest(
        UUID recipientUserId,
        UUID taskId,
        String taskName,
        UUID projectId,
        UUID organizationId
) {
}
