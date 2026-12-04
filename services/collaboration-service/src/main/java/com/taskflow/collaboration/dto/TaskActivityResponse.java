package com.taskflow.collaboration.dto;

import java.time.LocalDateTime;
import java.util.UUID;

public record TaskActivityResponse(
        UUID id,
        UUID taskId,
        UUID actorUserId,
        String actionType,
        UUID targetId,
        String summary,
        LocalDateTime createdAt
) {
}
