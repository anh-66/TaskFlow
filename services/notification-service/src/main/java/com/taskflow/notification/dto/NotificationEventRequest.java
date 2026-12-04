package com.taskflow.notification.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record NotificationEventRequest(
        @NotNull UUID recipientUserId,
        @NotBlank @Size(max = 40) String type,
        UUID taskId,
        @Size(max = 255) String taskName,
        UUID projectId,
        UUID organizationId,
        UUID senderUserId,
        @Size(max = 500) String message
) {
}
