package com.taskflow.collaboration.dto;

import java.util.UUID;

public record DirectMessageNotificationRequest(
        UUID recipientUserId,
        UUID senderUserId,
        UUID conversationId
) {
}
