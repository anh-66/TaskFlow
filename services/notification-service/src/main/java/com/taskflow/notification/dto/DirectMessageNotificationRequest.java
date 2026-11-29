package com.taskflow.notification.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record DirectMessageNotificationRequest(
        @NotNull UUID recipientUserId,
        @NotNull UUID senderUserId,
        @NotNull UUID conversationId
) {
}
