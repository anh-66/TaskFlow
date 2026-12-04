package com.taskflow.collaboration.dto;

import java.time.LocalDateTime;
import java.util.UUID;

public record TaskAttachmentResponse(
        UUID id,
        UUID taskId,
        UUID uploadedBy,
        String fileName,
        String contentType,
        long fileSize,
        LocalDateTime createdAt
) {
}
