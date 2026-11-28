package com.taskflow.notification.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record TaskAssignedNotificationRequest(
        @NotNull UUID recipientUserId,
        @NotNull UUID taskId,
        @NotBlank String taskName,
        @NotNull UUID projectId,
        @NotNull UUID organizationId
) {
}
